# R140 全局组件库主题桥与 release 打包

日期：2026-12-27　版本：v2.6（versionCode 26，未改）

## 改动

- `MainActivity.kt`：`ToolboxTheme` 内层、根 `Box` 外层新增 `MochiMaterialTheme(useMochiControls = true)`，全仓页面与弹窗统一走组件库主题映射。
- 只读当前 `MaterialTheme` 做映射，不改主题定义、配色、主题切换与偏好键；已有页面级主题桥保留并嵌套。

## 编译与打包

- `compileDebugKotlin` 通过（JDK 17，`-Xmx2560m`，4m03s）。
- `assembleRelease` 通过（JDK 17，`-Xmx2450m`，`--max-workers=1 --no-parallel --offline`，跳过 `lintVitalRelease`/`lintVitalAnalyzeRelease` 以免 4GB 容器 lint worker OOM，16m33s）。
- 产物：`app/build/outputs/apk/release/app-universal-release.apk`（另含 arm64-v8a / x86_64 分包）。

## 验证

- 4 项静态审计 + 质量门禁（906 文件 0 错 0 警）+ 安全回归 17/17 全过。
- 未真机/模拟器运行；versionCode 26 / versionName 2.6 不变。
