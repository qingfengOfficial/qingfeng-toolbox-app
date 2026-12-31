# ROUND289 / R60 报告：听歌识曲、权限版本适配与 MT 风格 APK 分析器

- 日期：2026-12-20（UTC+8）
- 版本：v3.0 / versionCode 30
- 源码根：`/home/user/Doubao/chats/38458298403296514/src`
- 备份：`/home/user/qf_r60_backup/`

## 一、本轮范围

1. 新增音乐「听歌识曲」并接入音乐顶栏、发现页与「我的」页。
2. 音乐 UI/动画增强：顶栏播放均衡器、识曲胶囊、发现页流光声波识曲卡片、识曲页完整动效。
3. 权限触发与 Android 版本适配：权限中心 8 模块、首次自动弹框、永久拒绝跳系统设置、返回刷新、Android 8–15 版本策略；补齐本地音乐、二维码、放大镜、分贝仪、清理、播放器/下载通知的权限流程。
4. MT 管理器诉求：MT 为闭源商业软件，不能移植源码；新增自研「APK 分析器」MT 风格子集（清单、签名、组件、权限、ZIP 结构与按项提取），不提供回编译/改包签名，双栏文件管理沿用既有实现。

## 二、关键实现

- `media/MusicRecognizer.kt`：`RecognizedSong`、`MusicRecognizer`（表单构造、OkHttp 匹配、返回解析、封面 HTTPS 归一）、`MicPcmRecorder`（AudioRecord 48k 单声道 PCM16，6 秒 + 450ms 防抖，44.1k 回退重采样补零到 288000 样本）。
- `media/MusicRecognizeScreen.kt`：隐藏 WebView + `shouldInterceptRequest` 服务 `assets/music_recognize/` 与 `/pcm`；`@JavascriptInterface` 回传指纹；状态机与动效、权限流程、结果播放；`MusicRecognizeBanner` 供发现页复用。
- `assets/music_recognize/`：`recognize.html`、`afp_bundle.js`（注入 `require/module` shim，替换 wasm 路径为 `afp.wasm`）、`afp.wasm`。
- `core/permission/PermissionCenter.kt`：模块扩为 WEATHER/ALARM/STEPS/CAMERA/MICROPHONE/AUDIO_LIBRARY/ALL_FILES/INSTALL_APPS；`runtimePermissionsFor(module, sdkInt)`、`requiresExactAlarm/FullScreenIntent/AllFilesAccess/InstallUnknownApps(sdkInt)`、`requirement(module, sdkInt)`、`allRequirements(sdkInt)`、请求记录、rationale/永久拒绝判定、五类系统设置跳转。
- `core/permission/PermissionGate.kt`：首次直接弹系统框，曾拒绝/仅特殊权限显示说明，永久拒绝引导系统设置，ON_RESUME 刷新，准时闹钟 → 全屏提醒串行。
- `ui/screens/PermissionCenterScreen.kt`：全 8 模块进度与缺失项操作按钮，ON_RESUME 刷新。
- 页面：`MusicLibraryScreen`（按版本请求音频权限+返回刷新+自动重载）、`QRCodeScreen`/`MagnifierScreen`（首次自动弹+永久拒绝设置）、`PhoneLabScreen` 分贝仪、`FileCleanerScreen`（可观察深度访问状态 + ON_RESUME）、`MediaPlayerScreen`/`MusicDiscoverScreen` 通知权限永久拒绝跳设置。
- `filetools/ApkAnalyzerScreen.kt`：`ApkInspector` + 分析页；工具「文件」分类新增「APK 分析器」（路由 `file_apk_analyzer`）。
- 路由：`QfRoutes.MUSIC_RECOGNIZE = "music_recognize"`、`QfRoutes.APK_ANALYZER = "file_apk_analyzer"`；`MainScreen` 注册（识曲页面包 `musicColorScheme`），两者均命中全屏路由前缀。
- 版本/文档：`AppVersion` 3.0/30 与新公告；`app/build.gradle.kts` 30/3.0；`README.md`；`CHANGELOG_v3.0.md`。

## 三、验证

- 桌面 Chromium 指纹链路（之前完成，非真机）：真实歌曲 6 秒 PCM → afp.wasm 指纹 1644 字符 → 网易云 audio/match 返回 `Komplexe - 雄之助`（id 1914659931，score 80），`from=0/4` 均命中。
- `:app:compileDebugKotlin`：修正 3 处编译错误后 BUILD SUCCESSFUL（`/home/user/qf_r60_compile2.log`）。
- `:app:testDebugUnitTest`：166/166 通过，36 套件（`/home/user/qf_r60_test3.log`）；新增 `MusicRecognizerTest` 4、`PermissionVersionPolicyTest` 4、`ApkInspectorTest` 3。
- Release：见 `CHANGELOG_v3.0.md` 与正式包说明。

## 四、未验证边界与风险

- 无真机/模拟器/ADB：听歌识曲在 Android WebView 内 wasm 执行、AudioRecord 48k 真机采集、网易云接口手机网络可用性未实测；权限弹窗与系统设置跳转、Android 10–15 差异仅静态核对与 JVM 纯函数单测；APK 分析器未用真实第三方 APK 真机点按。
- `afp_bundle.js` 为第三方开源仓库的浏览器适配产物，仅保留页面内注入 shim，不引入额外 Gradle 依赖；若后续升级上游需重做路径补丁与桌面链路复验。
- MT 管理器仅实现自研分析/提取子集，不包含其源码、回编译、DEX 反编译或改包签名。
