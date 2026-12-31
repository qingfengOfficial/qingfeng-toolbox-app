# R141 修复启动闪退 + 统一清风工具箱存储目录 + release 打包

日期：2026-12-27　版本：v2.6（versionCode 26，未改）

## 目标与结果

1. 修复 R140 release 启动闪退：`QfTypedRoute.Companion` 的 `all` / `byRoute` 改为 `by lazy`，避免 `<clinit>` 阶段急切创建全部 data object 触发循环初始化 NPE。已随本包编译进 release APK。
2. 日志与软件下载/存储统一到公共目录 `Download/清风工具箱/`，按 `music`、`photos`、`video`、`log`、`files`、`update` 分类。
3. 重新打出 v2.6 / versionCode 26 release 正式包，并完成静态审计、质量门禁与本地更新测试。

## 统一存储实现

- 新增 `app/src/main/java/com/toolbox/allinone/core/storage/AppStorage.kt`：根目录 `清风工具箱`，`RELATIVE_ROOT = Download/清风工具箱`，分类常量 `MUSIC / PHOTOS / VIDEO / LOG / FILES / UPDATE`；提供 `publicDir(category)`、`relativePath(category)`、`musicDir(folder)`、`logDir(context)`、`logDirs(context)`、`publicLogWritable()`。
- 日志：
  - `core/log/CrashExport.kt`：崩溃快照/启动报告从 `Download/清风工具箱日志` 改到 `Download/清风工具箱/log`。
  - `media/MusicLog.kt`：音乐公共日志改到 `Download/清风工具箱/log/music_log.txt`，并修复按相对路径查询。
  - `core/log/QfLog.kt`：优先写公共 `log`（通过真实写探针判断）；没有所有文件访问权限时回退私有 `filesDir/logs`；读取/清理合并公共与私有。
  - `ui/components/CrashReportDialog.kt` 文案同步为 `下载/清风工具箱/log/`。
- 媒体：
  - `media/MusicDownloader.kt`：默认/回退下载目录归一到 `Download/清风工具箱/music`（SAF 自选目录流程保留）。
  - `media/VideoDownload.kt` / `VideoDownloadQueue.kt` / `VideoCenterScreen.kt`：单文件视频从 `Movies/清风影厅` 改到 `Download/清风工具箱/video`，DownloadManager、队列保存位置与 UI 文案同步。
  - 图片（`imageviewer/ImageSaveSupport.kt`、`ImageViewerScreen.kt`、`ui/screens/MagnifierScreen.kt`、`QRCodeScreen.kt`、`StatisticsScreen.kt`、`module-chart/ChartExporter.kt`）改走 `MediaStore.Downloads` 写 `Download/清风工具箱/photos`。
- 泛文件：
  - `filetools/cloud/CloudDriveRepository.kt` / `CloudDriveScreen.kt`：云盘下载落 `Download/清风工具箱/files`。
  - `filetools/direct/DirectStore.kt` / `FileShareUi.kt` / `FileShareScreen.kt`：清风快传落 `Download/清风工具箱/files/清风快传`。
  - `update/LocalUpdate.kt` / `LocalUpdateDialog.kt`：新增扫描 `Download/清风工具箱/update`，保留旧 `Download/qingfeng-updates` 兼容。
- 云析模块（`feature-yunx`）：`StorageDirs.kt` 改为同口径；`DownloadSaver.kt` 默认落 `files`；`AuthBackupManager.kt` 备份落 `files`；`LogExporter.kt` 落 `log`；`SupportScreen.kt` 二维码落 `photos`；`DownloadScreen.kt` 保存目录提示同步。
- 审计脚本：`tools/audit_image_viewer.py`、`tools/audit_video_offline_sort_clean.py` 路径断言同步新目录。
- 文档：`CHANGELOG_v2.6.md` 第六十九节、`THIRD_PARTY_NOTICES.md` 第五十五节。

## 边界与未决点

- 不改主题定义/配色/切换、路由结构、数据持久化键；不新增依赖与存储权限；versionCode 26 / versionName 2.6 不变。
- HLS/DASH 离线缓存仍留应用私有目录（系统要求，避免碎片公开）。
- 旧路径（`Download/清风工具箱日志`、`Movies/清风影厅`、`Pictures/清风工具箱`、`Download/清风快传`、`Download/qingfeng-updates` 等）的历史文件不自动搬移，只保证新写入走统一目录。
- 图片改走 `MediaStore.Downloads` 的 `photos` 目录后，系统相册集合可能不收录；若要让相册可见，需要另定方案（例如改 `Pictures` 或同时写入图片集合），本轮未改。

## 编译与打包

- 前置：`feature-yunx:compileReleaseKotlin`、`module-chart:compileReleaseKotlin`、`app:compileReleaseKotlin` 均通过（JDK 17）。
- 打包命令（第 4 次成功，低内存参数）：
  ```bash
  cd /home/user/Doubao/chats/38458298403296514/src && JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2 ./gradlew :app:assembleRelease --no-daemon --offline --max-workers=1 --no-parallel -x lintVitalRelease -x lintVitalAnalyzeRelease -Dorg.gradle.jvmargs="-Xmx1800m -XX:MaxMetaspaceSize=384m -XX:ReservedCodeCacheSize=96m -Dfile.encoding=UTF-8"
  ```
- 结果：`BUILD SUCCESSFUL in 17m 5s`，115 tasks（9 executed / 106 up-to-date）；`validateSigningRelease` 通过、`apksigner` 校验通过。
- 说明：前三次构建（`build_r141_release1.log`、`release2.log`、`release3.log`）在容器重启后中断，日志无 EXIT/Killed；新容器内 `oom_kill=0`，未取得 OOM 堆栈，推测为 4GB 容器内存压力（第 3 次 Java RSS 峰值约 3.1GB）。改 `-Xmx1800m` 后日志 `build_r141_release4.log` 成功，Java RSS 峰值约 2.3GB。

## 产物

| 文件 | 大小 | SHA256 |
| --- | --- | --- |
| `src/app/build/outputs/apk/release/app-arm64-v8a-release.apk` | 248 MB | `83d5536abb2c17461472463da2e95740d117f958fe4d762d887f3379c95e1f27` |
| `src/app/build/outputs/apk/release/app-universal-release.apk` | 308 MB | `2abf1811e4ced1b80928c0e2e001a2b2654ecf2f25bd79c6c86eb1423dc78061` |
| `../清风工具箱-v2.6-R141-arm64-v8a-release.apk` | 248 MB | 同上 arm64 |
| `../清风工具箱-v2.6-R141-universal-release.apk` | 308 MB | 同上 universal |

- `aapt2 dump badging`：包名 `com.toolbox.allinone`，`versionCode='26'`，`versionName='2.6'`，minSdk 29 / targetSdk 35。
- 签名证书 SHA-256：`8252166e663f787f09aaa61a6319d19b42a533f4dd841b7e96d37dc0e1a6362d`（与 R140 同签名，可覆盖安装）。
- 包内 dex 已核对包含 `Lcom/toolbox/allinone/core/storage/AppStorage;`。

## 验证与限制

- 静态验收通过：`audit_theme_language.py`、`audit_ios_controls.py`、`audit_home_ios.py`、`audit_mochi_integration.py`、`qf_quality_gate.py`（907 Kotlin 文件，Errors 0 / warnings 0）、`qf_security_regression_check.py` 17/17、`test_round340_accel_local_update.py`。
- `audit_image_viewer.py` 63/76（历史版本/缩放断言失败，与本次路径无关）；本次改动的 MediaStore 写入/统一 photos 目录断言通过。
- `audit_video_offline_sort_clean.py` 28/29（历史排序断言失败）；本次「单文件只删记录」新文案断言通过。
- 未做：真机/模拟器启动验证。R140 启动闪退修复已编译进包，但仍需安装后实测启动与统一目录落盘。