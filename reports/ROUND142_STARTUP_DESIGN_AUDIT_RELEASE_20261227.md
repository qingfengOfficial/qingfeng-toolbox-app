# R142 全量启动与设计逻辑审计 + 单 arm64 release

日期：2026-12-27　版本：v2.6（versionCode 26，未改）

## 目标与结果

本轮按用户要求「全面检查设计逻辑、软件 bug，不要打不开的软件」，在 R141 修复 `QfTypedRoute.<clinit>` 闪退与统一存储目录之后，继续排查启动链、类型路由、偏好读取、外部入口白名单和打包配置，修复了 4 类实际设计逻辑问题，并把检查固化为静态审计脚本 + JVM 初始化回归单测。最终只产出一个 arm64-v8a release 正式包。

## 发现并修复的问题

1. **`WidgetCenter` 漏出类型路由总表**
   - 问题：`QfTypedRoute.all` 原先只有 170 项，而 `data object` 有 171 个；`WidgetCenter` 未纳入 `all`，导致 `fromLegacy("widget_center")` 返回 null，小组件中心深链只能退化为字符串跳转。
   - 修复：把 `WidgetCenter` 加入 `all`。

2. **重复路由对象 `Health` / `Device` 覆盖路由表**
   - 问题：`Health` 与 `ToolHealth` 都映射 `tool_health`，`Device` 与 `ToolDevice` 都映射 `tool_device`；`byRoute` 用后写覆盖前者，`fromScreen(Screen.Health)` / `fromScreen(Screen.Device)` 实际返回另一个对象，属于路由表不确定性。
   - 修复：删除重复的 `Health` / `Device` 对象，统一使用 `ToolHealth` / `ToolDevice`；同步把 `DiagnosticScreen` 中对 `QfTypedRoute.Device` 的旧引用改为 `ToolDevice`。审计脚本新增全仓扫描，禁止再引用已移除对象。
   - 结果：169 个静态 `data object` 与 `all` 的 169 项一一对应，无重复路由值。

3. **启动关键路径 SharedPreferences 强类型读取可能导致 `ClassCastException` 闪退**
   - 问题：主题、底部导航、首页收藏/公告/步数/天气、工具布局、饮水记录、音乐主题、阅读统计等启动关键路径直接调用 `getString/getInt/getBoolean/getFloat/getStringSet`；如果旧版本或异常数据把同名 key 写成其它类型，进 Activity/Compose 组合阶段会直接抛 `ClassCastException`。
   - 修复：新增 `core/storage/SafePrefs.kt`（`safeString`、`safeStringSet`、`safeInt`、`safeBoolean`、`safeFloat`，内部 `runCatching` 降级默认值）；替换 8 个启动关键文件的裸强类型读取：`HomeScreen.kt`、`MainScreen.kt`、`Navigation.kt`、`Theme.kt`、`ToolLayoutStore.kt`、`WaterIntakeStore.kt`、`MusicGlass.kt`、`ReaderReadingStatsStore.kt`。
   - 结果：坏 key 只回退默认值，不再拖垮启动；正常读取行为与 key 名不变。

4. **外部入口白名单漏掉大量内部路由，通知/自动化/小组件深链被静默拦截**
   - 问题：`MainActivity.sanitizeRoute` 原先手写白名单只覆盖部分 FeatureRegistry 与少量常量，漏了 `batch_tasks`（批量任务完成通知）、`reader_source_center`（阅读源更新通知）、`file_cleaner` / `file_insights`（自动化）、`automation`、`life_tools` 等；外部入口校验返回 null 后跳首页或忽略，用户表现为「点通知/卡片没反应」。
   - 修复：白名单改为 `FeatureRegistry.all + FeatureRegistry.bottom + QfTypedRoute.all.map { it.route } + 兼容显式列表`，既保持「只允许内部已注册目的地」的安全白名单，又随类型路由自动同步，不再漏新页面。

5. **只打一个包从交付约定落到构建配置**
   - 问题：此前 Gradle `splits.abi` 仍包含 `arm64-v8a`、`x86_64` 且 `isUniversalApk = true`，每次构建实际产出 3 个 APK，交付时再人工只挑 arm64。
   - 修复：`app/build.gradle.kts` 改为 `include("arm64-v8a")` + `isUniversalApk = false`；清理旧 release 输出后重新打包，release 目录只存在 `app-arm64-v8a-release.apk`，`output-metadata.json` 仅含 arm64-v8a 一项。

## 新增/修改文件

- 新增：`app/src/main/java/com/toolbox/allinone/core/storage/SafePrefs.kt`
- 新增：`tools/audit_r142_startup_safety.py`
- 新增：`app/src/test/java/com/toolbox/allinone/ui/QfTypedRouteStartupTest.kt`
- 修改：`ui/QfTypedRoutes.kt`、`MainActivity.kt`、`ui/DiagnosticScreen.kt`、`ui/theme/Theme.kt`、`ui/MainScreen.kt`、`ui/Navigation.kt`、`ui/HomeScreen.kt`、`ui/screens/ToolLayoutStore.kt`、`health/WaterIntakeStore.kt`、`media/MusicGlass.kt`、`reader/ReaderReadingStatsStore.kt`
- 修改：`tools/check_dex_runtime_classes.py`（新增 MainActivity、QfTypedRoute、SafePrefsKt、LogGuard、CrashReportStore 等 dex 必需类）
- 修改：`tools/audit_mochi_integration.py`（类型路由对象下限随去重更新为 169）
- 修改：`app/build.gradle.kts`（仅 arm64-v8a、关闭 universal APK）
- 文档：`CHANGELOG_v2.6.md` 第七十节、`THIRD_PARTY_NOTICES.md` 第五十六节、本报告、经验文件、`清风工具箱-打包规则.md`

## 验证

### 1. 静态审计与回归门禁

- `python3 tools/audit_r142_startup_safety.py`：全部 PASS
  - 类型路由对象 169 个 / `all` 169 项，无漏项、无重复路由值；
  - `QfRoutes` 154 个静态路由、`Screen` 24 个对象均有类型路由映射；
  - `MainScreen` 覆盖 172 个类型路由（含 8 个 ToolHub 静态路由由 `ToolHub.PATTERN` 承载）+ 3 个查询参数路由，无缺失；
  - 8 个启动关键文件无裸 SharedPreferences 强类型读取；
  - `MainActivity` 白名单纳入全部类型路由；
  - `ToolboxApp` 12 个启动步骤首步为 `LogGuard.install`，单步 catch Throwable 隔离；
  - Manifest 入口、`v2.6 / versionCode 26`、单 arm64 打包配置均符合。
- `audit_theme_language.py`、`audit_ios_controls.py`、`audit_home_ios.py`、`audit_mochi_integration.py`、`qf_quality_gate.py`、`qf_security_regression_check.py`、`test_round340_accel_local_update.py` 全部通过。
  - `qf_quality_gate.py`：908 个 Kotlin 源文件，XML 161/161，Composable destination 172 个，重复 destination route 0，未解析资源引用 0，Errors 0 / warnings 0。
  - 安全回归 17/17；本地更新静态核对 PASS。

### 2. JVM 初始化回归单测（真实验证启动类初始化）

- 命令：`:app:testReleaseUnitTest --tests com.toolbox.allinone.ui.QfTypedRouteStartupTest`，`-Xmx2560m`，`BUILD SUCCESSFUL in 24m 45s`。
- 结果：`TEST-com.toolbox.allinone.ui.QfTypedRouteStartupTest.xml` — **4 tests, 0 failures, 0 errors, 0 skipped**。
- 覆盖：`QfTypedRoute` 伴生对象与 `all` 列表真实初始化不抛 `ExceptionInInitializerError`；无重复路由；`WidgetCenter` 可从 `widget_center` 解析；`Screen.Health/Device` 正确映射到 `ToolHealth/ToolDevice`；`tool_hub/time` 静态路由与参数化路由可解析。
- 说明：首次用 `-Xmx1800m` 执行时 `:app:compileReleaseKotlin` 出现 `OutOfMemoryError: Java heap space`（`Not enough memory to run compilation`），改用 `-Xmx2560m` 后通过；4GB 容器需保留该堆参数。

### 3. Release 编译与打包

- 命令：
  ```bash
  cd /home/user/Doubao/chats/38458298403296514/src && JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2 ./gradlew :app:assembleRelease --no-daemon --offline --max-workers=1 --no-parallel -x lintVitalRelease -x lintVitalAnalyzeRelease -Dorg.gradle.jvmargs="-Xmx2560m -XX:MaxMetaspaceSize=512m -XX:ReservedCodeCacheSize=128m -Dfile.encoding=UTF-8"
  ```
- 结果：`BUILD SUCCESSFUL in 29m 51s`，115 tasks（12 executed / 103 up-to-date），`validateSigningRelease` 通过，`apksigner` 校验通过（v2 签名）。
- 过程说明：单测构建结束后遗留一个 `GradleDaemon`（PID 5304，RSS 约 2.0GB），导致随后打包阶段容器内存接近 4GB 上限、dexBuilder 明显变慢；`pgrep` 确认其属于已完成单测的旧进程后终止，打包继续并成功。该问题不是应用代码问题，后续应在每次 Gradle 构建后检查残留 daemon。

### 4. APK 校验

- 产物（仅一个）：
  - `src/app/build/outputs/apk/release/app-arm64-v8a-release.apk`
  - 项目根副本：`../清风工具箱-v2.6-R142-arm64-v8a-release.apk`
  - 大小：259,824,864 字节（约 248 MiB）
  - SHA256：`45104992a2c4b0664bb4f6376efec13b99e0b2bf08a1037275b59fc3b5f981b8`
  - `output-metadata.json` 只列出 arm64-v8a 一项；release 目录不再存在 universal / x86_64 APK。
- `aapt2 dump badging`：`package: name='com.toolbox.allinone' versionCode='26' versionName='2.6'`，`targetSdkVersion:'35'`，`native-code: 'arm64-v8a'`，`application-label:'清风工具箱'`。
- `apksigner verify --verbose --print-certs`：`Verifies`，APK Signature Scheme v2: true；证书 SHA-256 `8252166e663f787f09aaa61a6319d19b42a533f4dd841b7e96d37dc0e1a6362d`（与 R140/R141 同签名，可覆盖安装）。
- `python3 tools/check_dex_runtime_classes.py <apk>`：关键运行类全部已定义（含 `ToolboxApp`、`MainActivity`、`QfTypedRoute`、`QfTypedRoute$Companion`、`SafePrefsKt`、`CrashExport`、`LogGuard`、`CrashReportStore`，以及 coroutines/WorkManager/Room 类；dex 中 `kotlinx/coroutines` 类 922 个）。
- 字节码核对：
  - `javap -c -p QfTypedRoute.class` 的 `static {}` 只执行 `Companion` 初始化 + 两次 `LazyKt.lazy(...)` 并写入 `all$delegate` / `byRoute$delegate`，不急切访问任何 data object；
  - `QfTypedRoute$Companion.getAll()/getByRoute()` 只调用 `Lazy.getValue()`；
  - 从最终 APK 提取包含 `QfTypedRoute` 的 `classes10.dex`，`dexdump -d` 确认 `<clinit>` 仅调用 `LazyKt.lazy` 并写入 `all$delegate` / `byRoute$delegate`，与源码结论一致；
  - `all_delegate$lambda$0` 数组长度为 169，与静态对象 169 个一致。

## 边界与未做项

- **未真机/模拟器启动实测**：当前 VM 无 emulator / system image，`adb devices` 为空。本轮以「JVM 真实初始化单测 + 静态审计 + release 编译 + APK/dex 字节码校验 + 签名校验」作为可验证证据，不能声称真机启动已通过；仍建议在 vivo 真机安装本包做一次冷启动验证。
- 未修改主题定义/配色、数据持久化键、依赖、网络接口、版本号与签名；未改 `QfRoutes` 语义与页面业务逻辑。
- `SafePrefs` 仅加固启动关键路径 8 个文件；其他非启动页面仍有直接 SharedPreferences 读取，若后续需要可逐页迁移，但不在本轮启动风险范围内。
- 历史 R141 遗留：图片写 `MediaStore.Downloads/photos` 可能不被系统相册集合收录；旧目录历史文件不自动迁移；与本轮无关，未改。
- 未修改 `gradle.properties`，仅在命令行临时指定 `-Xmx2560m`；4GB 构建容器后续若全量编译，应继续使用 2560m 堆并避免 Gradle daemon 残留。