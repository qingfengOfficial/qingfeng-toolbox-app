# 清风工具箱 v3.0 更新公告记录

> 记录时间：2026-12-20（UTC+8）  
> 版本基线：versionName 3.0 / versionCode 30（R60）  
> 主题：听歌识曲 + 音乐界面增强 + 全版本权限触发适配 + MT 风格 APK 分析器

## 一、新增「听歌识曲」

- 入口：音乐顶栏「识曲」胶囊、音乐发现页「听歌识曲」流光声波卡片、「我的」页「你的音乐」首项；新路由 `music_recognize`（`QfRoutes.MUSIC_RECOGNIZE`，走音乐主题配色）。
- 采集与指纹：`media/MusicRecognizer.kt` 使用 `AudioRecord` 以 48 kHz 单声道 PCM16 录制 6 秒（设备不支持 48 kHz 时回退 44.1 kHz 并重采样到 288000 样本），通过隐藏 WebView 加载 `assets/music_recognize/recognize.html`，在 `shouldInterceptRequest` 中提供 `afp_bundle.js`、`afp.wasm` 与 `/pcm`；页面调用 `module.exports.Encode(data,0,6,0)` 生成声学指纹并回调 `QfFingerprintBridge`。
- 匹配：`MusicRecognizer.matchFingerprint` 向 `https://interface.music.163.com/api/music/audio/match` 提交 `sessionId / algorithmCode=shazam_v2 / duration=6 / rawdata=<指纹> / times=2 / decrypt=1`；`parseMatchResponse` 读取 `data.result[].song`（id、name、artists、album、duration、score）并按匹配度去重排序，封面 URL 统一升级 HTTPS。只上传声学指纹，不上传原始录音。
- 页面：`media/MusicRecognizeScreen.kt` 含 IDLE / LISTENING / ENCODING / MATCHING / RESULT / ERROR 状态机；黑胶旋转、三圈呼吸声波、聆听进度环、32 条实时波形、弹簧按钮与结果入场动画；结果卡支持封面/匹配度/命中位置展示与直接播放。麦克风权限首次进入自动弹系统框，永久拒绝引导系统设置，返回自动刷新。
- 指纹参考开源项目 `/home/user/qf_r60_ref/NeteaseCloudMusic-Audio-Recognize` 的 `afp.wasm` / 浏览器 bundle（仅作协议与指纹算法参考，最终改为页面内注入 `require/module` 适配层，无额外依赖）。
- 端到端验证（桌面 Chromium，非安卓真机）：用真实歌曲 6.2 秒 48 kHz PCM 生成 1644 字符指纹，POST 匹配接口返回 `Komplexe - 雄之助`（song id 1914659931，score 80，时长 138080 ms）；`from=0` 与 `from=4` 两种偏移均命中。

## 二、音乐 UI 与动画增强

- `MusicTopBar` 新增「识曲」胶囊（44dp 触控高度，跟随 Voyage/原生主题配色与边框），左侧黑胶按钮在播放中切换为跳动的四柱均衡器（暂停时恢复静态音符）。
- 发现页搜索条下新增 `MusicRecognizeBanner`：流光斜扫 + 9 柱声波缓慢起伏 + NEW 徽标 + 圆形麦克风 +「开始识别」胶囊，四套音乐主题共用同一信息结构，仅配色/圆角跟随主题。
- `MusicMineScreen`「你的音乐」分组新增「听歌识曲」入口（Mic 图标 + 说明文案）。

## 三、全版本权限触发适配与权限中心

- 重写 `core/permission/PermissionCenter.kt`：
  - 模块从 3 个扩至 8 个：WEATHER / ALARM / STEPS / CAMERA / MICROPHONE / AUDIO_LIBRARY / ALL_FILES / INSTALL_APPS。
  - 版本策略：`runtimePermissionsFor(module, sdkInt)`（Android 13+ 音频用 `READ_MEDIA_AUDIO`、旧版用 `READ_EXTERNAL_STORAGE`；Android 13+ 闹钟通知用 `POST_NOTIFICATIONS`；Android 10+ 步数用 `ACTIVITY_RECOGNITION`）；`requiresExactAlarm(31+)`、`requiresFullScreenIntent(34+)`、`requiresAllFilesAccess(30+)`、`requiresInstallUnknownApps(26+)`。
  - 请求记录 `markPermissionRequested / wasPermissionRequested`、`shouldShowRationale`、`isPermanentlyDenied`；系统设置跳转 `openAppSettings / openExactAlarmSettings / openFullScreenIntentSettings / openAllFilesSettings / openInstallUnknownAppsSettings`（带 NEW_TASK 与失败回退）。
- 重写 `core/permission/PermissionGate.kt`：首次进入若缺失权限且从未请求过则**直接弹系统权限框**；曾拒绝或只缺特殊权限时展示说明框；永久拒绝弹出「前往系统设置」；从系统设置返回 `ON_RESUME` 自动刷新，特殊设置按准时闹钟 → 全屏提醒串行引导。
- 重写 `ui/screens/PermissionCenterScreen.kt`：列出全部 8 模块与缺失项，进度条 + 就绪数，`ON_RESUME` 刷新，按缺失项显示授权/系统设置/准时闹钟/全屏提醒/所有文件访问/安装未知应用按钮，按钮行横向滚动避免溢出。
- 补齐页面权限触发：
  - `MusicLibraryScreen`：首次进入未授权且未请求过自动弹对应版本音频权限；永久拒绝显示系统设置入口；返回前台刷新并在授权后自动 reload。
  - `QRCodeScreen` / `MagnifierScreen`：首次进入自动弹相机框，永久拒绝不再空弹并引导系统设置，返回刷新。
  - `PhoneLabScreen` 分贝仪：首次进入自动弹麦克风框，永久拒绝引导系统设置，返回刷新。
  - `FileCleanerScreen`：`hasDeepAccess` 改为可观察状态，`ON_RESUME` 重读 `Environment.isExternalStorageManager()`，修复从系统设置返回不刷新。
  - `MediaPlayerScreen` 与 `MusicDiscoverScreen` 下载通知权限：永久拒绝时改跳系统设置，不再无效重复 launch。
- 静态核对：`AndroidManifest.xml` 已声明上述全部权限（含 `POST_NOTIFICATIONS`、`SCHEDULE_EXACT_ALARM`、`USE_FULL_SCREEN_INTENT`、`MANAGE_EXTERNAL_STORAGE`、`REQUEST_INSTALL_PACKAGES`、`ACTIVITY_RECOGNITION`、`CAMERA`、`RECORD_AUDIO`、定位）；`StatusNotifier` 保留 Android 13+ 无通知权限直接 return 与 Android 14+ `canUseFullScreenIntent()` 判断。

## 四、MT 风格 APK 分析器（自研子集，非 MT 源码移植）

- 说明边界：MT 管理器是闭源商业软件，无法移植其源码；本轮新增 `filetools/ApkAnalyzerScreen.kt` 的「APK 分析器」（工具分类「文件」，路由 `file_apk_analyzer`），仅实现自研的 MT 风格常用分析/提取能力，不含 MT 源码，不提供回编译与改包签名；双栏文件管理沿用既有 `FileBrowserScreen`。
- 能力：通过 SAF 选择 APK；`ApkInspector.inspect` 本地解析应用名、包名、版本/版本号、min/target SDK、DEBUG 标记、文件大小与 SHA-256；`PackageManager.getPackageArchiveInfo` 读取签名证书 SHA-256、组件数量（Activity/Service/Receiver/Provider）与权限列表；`ZipFile` 统计 ZIP 总条目、DEX 数、ABI、`resources.arsc`，按类型与体积排序展示前 160 项（AndroidManifest、classes*.dex、lib/*.so、resources.arsc、META-INF 签名、assets、其他）；支持将单个条目提取到用户通过 SAF 选择的位置。
- 纯函数单测：条目分类、ABI 解析、排序等级、字节格式化与 SHA-256。

## 五、版本与验证

- 版本升级：`AppVersion.NAME = "3.0"`、`CODE = 30`，`app/build.gradle.kts` versionCode 30 / versionName 3.0；应用内公告新增 `v3_0_recognize_permission_apk_2026_12_20`；README 顶部更新为 v3.0。
- 编译：`:app:compileDebugKotlin` 首轮报 `MusicTopBar` 均衡器 `getValue`/Float-Double、`PermissionCenterScreen` 缺 `Scaffold` 导入、`ApkAnalyzerScreen` 模板引号错误（`/home/user/qf_r60_compile1.log`），修正后 SECOND PASS BUILD SUCCESSFUL 4m37s（`/home/user/qf_r60_compile2.log`）。
- 单测：`:app:testDebugUnitTest` 全量 166 项通过（0 失败 0 错误 0 跳过，36 个测试套件，`/home/user/qf_r60_test3.log`；前两轮分别为识曲样例 score 字段位置与权限 requirement 依赖本机 SDK_INT 导致的测试失败，已把 `requirement(module, sdkInt)` 改为可注入版本参数）。新增单测 11 项：`MusicRecognizerTest`（4 项）、`PermissionVersionPolicyTest`（4 项）、`ApkInspectorTest`（3 项）。
- Release：先 `:app:mergeDexRelease`（`-Xmx2300m`）BUILD SUCCESSFUL 9m5s（`/home/user/qf_r60_release1.log`）；再 `:app:assembleRelease -x lintVitalAnalyzeRelease -x lintVitalRelease`（`-Xmx1536m -XX:MaxMetaspaceSize=448m -XX:ReservedCodeCacheSize=128m`）BUILD SUCCESSFUL 3m40s（`/home/user/qf_r60_release2.log`）。三包位于 `清风工具箱-v3.0-R60-正式包/`：arm64-v8a 182620164B `/125bb44a...a506e`、universal 244783820B `/8c212e8f...aa10`、x86_64 189829342B `/3b9cf166...e4f73`；`aapt2` 确认为 3.0/30、minSdk 29 / targetSdk 35，`apksigner` 签名 SHA-256 `8252166e...a6362d`，内置 `assets/music_recognize/*`，dex 标记命中新公告 ID 与新增类名。
- **未验证边界**：无 ADB/真机/模拟器，听歌识曲在安卓 WebView 内运行 afp.wasm、麦克风 48 kHz 采集、网易云接口在手机网络下的可用性未真机实测；Android 10–15 各版本权限弹窗、系统设置跳转、全屏提醒/所有文件/安装未知应用入口未真机实测；APK 分析器未用真实第三方 APK 在真机点按验证；以上仅通过编译、JVM 单测、静态核对与桌面 Chromium 指纹链路验证确认。
