# Round 131：全量类型路由迁移、全面静态查错与 release 正式包

- 日期：2026-12-27
- 任务卡：`.tasks/r131-typed-routes-release/brief.md`
- 版本：v2.6 / versionCode 26（未改动）
- 结论：**完成**。类型路由覆盖全部 171 个静态路由对象与 6 个参数化路由；6 项静态检查全过；`:app:assembleRelease` 成功出包（`BUILD SUCCESSFUL in 6m 17s`），arm64 正式包已签名校验并复制到项目根目录。

## 一、本轮范围

用户要求「继续你说的，还有全面检查 bug，然后编译 Realease」：

1. 继续 R130 未完成的类型安全路由迁移（R130 只迁移 26 个类型对象 + 3 个参数化类，本次补齐剩余全部）；
2. 全面静态查错：4 项既有审计 + 质量门禁 + 安全回归检查 + 路由残留扫描 + APK 运行时 DEX 类检查；
3. 离线编译验证并编译 release 正式 APK。

## 二、全量类型路由迁移

- `app/src/main/java/com/toolbox/allinone/ui/QfTypedRoutes.kt`
  - 静态 `data object` 从 26 个扩充到 **171 个**（覆盖 `QfRoutes.kt` 中 144 个静态常量 + `Screen` 已有目的地，新增 `WidgetCenter` 等）。
  - 参数化 `data class` 共 **6 个**：`LifeTool(toolId)`、`ToolHub(hubId)`、`PlaylistDetail(playlistId)`、`MusicAlbum(catalogId)`、`MusicArtist(catalogId)`、`OnlinePlaylist(playlistId)`；后三者带 `PATTERN` 并注册进 `fromLegacy` 前缀解析。
  - 保留 `fromLegacy(route)` / `fromScreen(screen)` 兼容桥与 `NavController.navigateTyped` / `navigateRootTabTyped`。
- `MainScreen.kt`：全部 `composable(...)` 注册改用 `QfTypedRoute.X.route` 或参数路由 `.PATTERN`（共 172 个目的地；仅查询参数/文件 URI 等动态技术路由保留原有 pattern）。
- 全站业务页面：迁移 **119 处** `navigateTyped(...)` 调用，涉及 `FileToolsScreen`、`ImageViewerScreen`、`MusicCatalogDetailScreen`、`MusicCatalogScreens`、`MusicDailyScreen`、`MusicDiscoverScreen`、`MusicHomeScreen`、`MusicLibraryScreen`、`MusicMineScreen`、`MusicSearchScreen`、`PlaylistScreen`、`VideoCenterScreen`、`ReaderHubScreen`、`HomeScreen`、`FavoritesScreen`、`DataCenterScreen`、`DiagnosticScreen`、`LifeToolsScreen`、`ToolManagerScreen`、`ToolsScreen`、`WorkbenchScreen` 等。
- 清理结果：全仓 `.navigate("` 字面量跳转 **0 处**；跨包调用文件补齐 `import com.toolbox.allinone.ui.navigateTyped`（20 个文件）。
- 修正点：正则批量替换曾漏掉右括号、生成 `QfTypedRoute.X { ... }` 错误语法，已逐行括号扫描确认 0 处未闭合；音乐三类参数 ID 为 `Long`，统一在调用点 `.id.toString()` 匹配 `String` 路由参数。

## 三、全面查错与静态检查

| 检查 | 结果 | 说明 |
| --- | --- | --- |
| `audit_mochi_integration.py` | 通过 | 升级到 R131 断言：≥170 个静态类型对象、6 个参数化类、全仓无 `.navigate("` 字面量、MainScreen 无旧 `TOOL_HUB` 字符串注册 |
| `audit_ios_controls.py` | 通过 | 控件/动效契约 |
| `audit_home_ios.py` | 通过 | 53 项首页配色与路径契约 |
| `audit_theme_language.py` | 通过 | 主题语言接入 |
| `qf_quality_gate.py` | 通过 | 161/161 XML、906 个 Kotlin 文件、172 个目的地重复路由 0、139 个资源引用未解析 0 |
| `qf_security_regression_check.py` | 17/17 通过 | 视频 URL userInfo 拦截、播放队列独立快照等 |

查错中修复的检查脚本问题（非业务逻辑）：

1. `qf_security_regression_check.py` 两条断言停留在旧实现文字：`encodedAuthority.orEmpty().contains('@')` 已改为更直接的 `authority.isBlank() || authority.contains('@')`；`val candidateQueue = when (selectedTab)` 已改为支持显式队列覆盖的 `val candidateQueue = queueOverride ?: when (selectedTab)`。已按当前实现更新断言，安全语义未放宽。
2. `qf_quality_gate.py` 原先把不同 `values-*` 限定目录（`values` / `values-night` / `values-v31` / `values-night-v31`）中同名 style 误判为重复资源；Android 允许限定目录覆盖，已改为仅同一资源目录内重复才报错。

## 四、编译与 release 打包

1. `:app:compileDebugKotlin --offline` 第 1 轮（`build_r131_try1.log`）：188 个错误——批量替换漏右括号 + 缺 `navigateTyped` 扩展函数 import，已修复。
2. 第 2 轮（`build_r131_try2.log`）：15 个参数类型错误——音乐 `Long` ID 传入 `String` 类型路由，已修复。
3. 最终 `:app:compileDebugKotlin --offline`（`build_r131_try3.log`）：**BUILD SUCCESSFUL in 10m 11s**（仅既有弃用/类型推断告警，0 error）。
4. `:app:assembleRelease` 第 1 轮（`build_r131_release1.log`）：离线缓存缺 3 个 release 运行期 JAR（`lifecycle-common-java8:2.10.0`、`kotlinx-serialization-json-jvm:1.11.0`、`poko-annotations-jvm:0.21.1`），联网补齐。
5. 第 2 轮（`build_r131_release2.log`）：`mergeExtDexRelease` 在 2400m 堆下内存耗尽卡死（同 R124 的 4GB 容器 OOM 风险），终止后用 `Xmx2600m / MaxMetaspaceSize=256m / ReservedCodeCacheSize=64m` 离线续跑。
6. 第 3 轮（`build_r131_release3.log`）：**BUILD SUCCESSFUL in 6m 17s（115 tasks: 13 executed, 102 up-to-date）**；打包任务内置产物校验输出「APK 签名 OK（apksigner）」。

### 产物校验

| 项目 | 结果 |
| --- | --- |
| APK | `app/build/outputs/apk/release/app-arm64-v8a-release.apk`（260,365,536 字节） |
| SHA-256 | `c76b96e62e0639ae3cff8e35579d45021ef674c8e5ae7a6feb95f3461d75ebcb` |
| 版本 | `versionCode=26`、`versionName=2.6`（aapt2 badging 实测） |
| 签名 | `apksigner verify --print-certs` 通过；`CN=Qingfeng, OU=Toolbox, O=Qingfeng`；SHA-256 `8252166e663f787f09aaa61a6319d19b42a533f4dd841b7e96d37dc0e1a6362d` |
| DEX 运行时类 | `check_dex_runtime_classes.py`：全部关键类已定义，OK |
| universal APK | `app-universal-release.apk`（322,971,709 字节，SHA-256 `30266517159ad9e2fea0c8676a49738d784a62a93b6171d5574a5c6d12718b68`） |
| 交付副本 | `清风工具箱_v2.6_R131_类型路由_正式版_20261227_arm64-v8a-release.apk`（项目根目录，字节与构建产物一致） |

## 五、边界与未做

- release 与 debug 签名不同（`CN=Qingfeng` vs Android Debug），安装前需卸载旧 debug 或旧签名的包。
- 未真机/模拟器运行，未跑 screenshotTest；静态审计与编译通过不等价于运行时全量验证。
- 未改 `versionCode 26 / versionName 2.6`；未新增依赖（仅补齐离线缓存缺失的已有依赖 JAR 缓存）。
- 动态技术路由（查询参数/文件 URI/MediaPlayer 等）保留字符串 pattern，由各自 Route 对象管理。