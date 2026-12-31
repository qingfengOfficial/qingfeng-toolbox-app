# R127 接入官方组件库 0.7.0 与全部已发布子模块并新增设计组件图册（2026-12-26）

## 一、结论

按用户确认的方案「接入官方库 + 包含全部子模块」，已把 `io.github.feice11` 的 7 个已发布 Maven 模块（`mochi-compose`、`mochi-ios`、`mochi-nothing`、`mochi-icons`、`mochi-material3`、`mochi-nav-typed`、`mochi-navigation3`，均为 `0.7.0`）接入工程，并新增可交互的「设计组件图册」页（设置 → 设计规范预览下方「设计组件图册」）。`:app:compileDebugKotlin` 离线编译通过（BUILD SUCCESSFUL in 5m 50s）。

## 二、方案与核实依据

- 仓库 `feice11/mochi-compose`（Apache-2.0，本地镜像 `/home/user/refs/mochi-compose` commit `7f70c868`）共 60 份组件文档。Maven Central 实际最新发布为 **0.7.0**（`maven-metadata.xml` 的 `<release>0.7.0</release>`；README 写的 0.7.1 尚未发布）。
- 已发布模块（均 0.7.0）：`mochi-compose`、`mochi-ios`、`mochi-nothing`、`mochi-icons`、`mochi-material3`、`mochi-nav-typed`、`mochi-navigation3`；**`mochi-markdown` 未发布**（Maven Central 404），本轮未列入依赖。
- 兼容性：`mochi-compose-android:0.7.0` 的 Gradle module 元数据基于 Compose BOM `2026.02.00`，本工程为 `2026.06.01`（ui 1.11.4）；minSdk 23 / compileSdk 36，本工程 minSdk 29 / compileSdk 36；`backdrop 1.0.6` 与工程原依赖同版本。
- 传递依赖由 Gradle 元数据解析：`androidx.graphics:graphics-shapes:1.1.0`、`kotlinx-collections-immutable:0.5.2`、`material-color-utilities:4.1.1`、`capsule:2.1.3`、`kotlinx-serialization-core/json:1.11.0`（把工程原有 1.7.3 提升至 1.11.0）、`androidx.navigation3:navigation3-runtime:1.0.1`（带入 lifecycle 2.10.0 等）。
- 接入范式：`docs/zh_CN/guide/material3.md`（`MochiMaterialTheme` 保留 Material 3 宿主）、`getting-started.md`、`mochi-ios`/`mochi-nothing` 的 `MochiIosTheme`/`MochiNothingTheme`、`mochi-icons` 的 `MochiLucideIcon`。

## 三、改动清单

| 文件 | 改动 |
|---|---|
| `app/build.gradle.kts` | 新增 7 个 `io.github.feice11:*:0.7.0` 依赖及版本兼容注释；不写 `mochi-markdown` |
| `ui/screens/MochiGalleryScreen.kt`（新建） | 图册页：外层 `MochiMaterialTheme(useMochiControls = true)` 保留宿主 Material 3 主题；演示 22 个组件族，附 iOS/点阵两套外观卡片、Lucide 图标与 60 份组件目录文案 |
| `ui/QfRoutes.kt` | 新增 `const val MOCHI_GALLERY = "mochi_gallery"` |
| `ui/MainScreen.kt` | 给 `SettingsScreen` 传 `onOpenMochiGallery`；注册 `composable(QfRoutes.MOCHI_GALLERY)` → `MochiGalleryScreen` |
| `ui/screens/SettingsScreen.kt` | 新增参数 `onOpenMochiGallery`；「设计规范预览」下方新增「设计组件图册」入口 |
| `THIRD_PARTY_NOTICES.md` | 追加「四十二、R127」：上游、7 个模块、Lucide ISC、传递依赖、未接入模块与验证边界 |
| `licenses/mochi-compose-Apache-2.0.txt`、`licenses/mochi-icons-Lucide-ISC.txt`（新建） | 许可原文拷贝 |
| `tools/audit_mochi_integration.py`（新建） | 静态审计：依赖、组件族调用、路由/入口、文案禁参考品牌、许可、versionCode/versionName |
| `CHANGELOG_v2.6.md` | 追加第五十五节 R127 |

### 图册页组件覆盖

- 列表：`MochiListSection`、`MochiListRow`、`MochiListButton`
- 操作：`MochiButton`（Filled/Tonal/Outlined/Text）、`MochiProgressRing`、`MochiStepper`、`MochiSwitch`、`MochiCheckbox`、`MochiChip`、`MochiSegmentedControl`
- 数值与进度：`MochiSlider`、`MochiWavyProgressBar`、`MochiTaskProgressCard`
- 输入与反馈：`MochiTextField`、`MochiDialog`、`MochiToastHost`/`rememberMochiToastState`（含 `showUndo`）、`MochiBadge`
- 图形：`MochiPrivacyBox`（点击切换隐藏）、`MochiLucideIcon`
- 子模块：`MochiIosTheme`（iOS 外观卡片）、`MochiNothingTheme`（点阵外观卡片）、`MochiMaterialTheme`（主题桥接）、`mochi-icons`；`mochi-nav-typed` / `mochi-navigation3` 已随依赖接入但未新建导航栈。

## 四、失败与修正记录

1. 首次离线编译 `checkDebugAarMetadata` 失败：依赖解析任务只缓存了 POM/元数据，未下载 AAR；改联网执行 `:app:kspDebugKotlin` 补齐（BUILD SUCCESSFUL 2m 39s，`build_r127_ksp.log`）。
2. 第二次离线编译 `:app:compileDebugKotlin` 报 10 处 `Unresolved reference`：
   - `MochiLoadingButton`、`MochiStat`/`MochiStatRow`、`MochiButtonDefaults.destructiveColors()` 存在于本地镜像 main（0.7.2-SNAPSHOT）与文档，但 **0.7.0 发布源码/二进制没有**（抓取 `mochi-compose-android-0.7.0-sources.jar` 核对确认）。
   - 修正：图册改用 0.7.0 实际 API——用 `MochiListRow` 展示三项读数、`MochiButton(enabled = !loading)` + `MochiProgressRing` 演示加载态、`MochiButtonStyle.Text` 演示撤销提示；同步更新审计脚本与任务卡。
3. 离线缺 3 个传递 JAR（`lifecycle-common-jvm 2.10.0`、`kotlinx-serialization-core-jvm 1.11.0`、`kotlinx-collections-immutable-jvm 0.5.2`），由联网 KSP 步骤补齐后离线编译不再报错。

## 五、验证证据

- 静态审计：`python3 tools/audit_mochi_integration.py` 通过（7 个模块 / 图册页 22 个组件族 / 路由与入口 / 许可 / 版本号）；`audit_theme_language.py`、`audit_ios_controls.py`、`audit_home_ios.py`（53 项）全部通过。
- 依赖解析：`./gradlew :app:dependencies --configuration debugCompileClasspath` 退出码 0（`dep_r127.log`），确认 7 个 mochi 模块全部落到 `*-android:0.7.0`。
- 编译：`./gradlew :app:compileDebugKotlin --offline --max-workers=1 --no-daemon --no-parallel -Dorg.gradle.jvmargs="-Xmx2400m -XX:MaxMetaspaceSize=384m -XX:ReservedCodeCacheSize=96m -Dfile.encoding=UTF-8"` → **BUILD SUCCESSFUL in 5m 50s**，60 tasks（日志 `build_r127_compile5.log`）。
- 版本：`versionCode = 26`、`versionName = "2.6"` 未改动。

## 六、未做与边界

- 未打包 APK（需用户明确要求）；未真机/模拟器运行，图册的实际观感、触摸与动效未做实机验证。
- 未跑 screenshotTest 渲染图册截图。
- `mochi-markdown` 未发布 Maven，未接入。
- `mochi-nav-typed`、`mochi-navigation3` 仅完成依赖接入与编译，未把应用现有 Navigation Compose 路由迁移过去。
- 现有页面本次未做逐页替换为 mochi 组件；图册页是接入验证与展示入口。
