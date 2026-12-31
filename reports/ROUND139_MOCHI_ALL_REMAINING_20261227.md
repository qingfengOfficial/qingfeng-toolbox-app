# R139 全仓剩余页面一次性批量迁移（编译校验版）

日期：2026-12-27　版本：v2.6（versionCode 26，未改）

## 目标

在用户允许编译校验的前提下，一次性把全仓剩余含旧控件文件迁移到 mochi-compose 组件库，并把旧控件直调清零。

## 结果

- 迁移覆盖 **129 个文件**：`NativeSurfaceCard` 117 处、`FilterChip`/`AssistChip` 248 处、`OutlinedTextField` 266 处。
- 全仓旧控件直调清零：仅保留 `ui/theme/QfButtons.kt` 的 `QfFilterChip` 与 `ui/theme/ThemeComponents.kt` 的 `NativeSurfaceCard` 包装内部实现；`CinemaFilterChip` 业务封装未动。
- 点击卡片 3 处：`RadioScreen`、`NotificationCenterScreen`、`ToolManagerScreen` 改为 `MochiListCard + Modifier.clickable`。
- 特殊控件收尾：`MtFileBrowserUi` 搜索框、`CurrencyScreen` 货币下拉展示框、`VideoDiscoveryScreen`/`MemoScreen` 残留芯片、`MemoScreen` 分类芯片去尾随图标。
- 新增 `tools/bulk_migrate_mochi.py`（括号/字符串感知的批量迁移脚本）备查。

## 编译与静态验证

- `compileDebugKotlin` 通过：`JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2 ./gradlew :app:compileDebugKotlin --no-daemon --offline --max-workers=1 -Dorg.gradle.jvmargs="-Xmx2560m -XX:MaxMetaspaceSize=512m -XX:ReservedCodeCacheSize=128m -Dfile.encoding=UTF-8"`（`BUILD SUCCESSFUL in 6m 59s`）。
- 说明：首次默认 `-Xmx1792m` 在 4GB 容器全量编译 OOM，改用命令行覆盖 `-Xmx2560m` 后通过；未改 `gradle.properties`。
- 4 项静态审计 + 质量门禁（906 文件 0 错误 0 警告）+ 安全回归 17/17 全过。
- 未打包 APK、未真机运行；主题定义/配色/切换、路由、数据层与持久化键未改。

## 已知边界

- 统一组件库化只把控件换成组件库实现；个别自定义样式参数（如旧 `colors`、`trailingIcon`、chip 内自定义字号/截断）在映射时做了简化，后续可按视觉验收微调。
- 未对所有页面逐个加 `MochiMaterialTheme(useMochiControls = true)` 主题桥；新迁移文件继承组件库默认主题/已有页面主题桥，编译通过但视觉一致性建议实机抽查。
