# Round301 · 清风工具箱 v2.6 R72：图片对比/音频封面直移 + EXIF 隐私清理 + 动效打磨

日期：2026-12-23；版本：**2.6 / versionCode 26（不变）**

## 背景

用户选择「全部」四个方向：继续直移 ImageToolbox 轻量模块、强化 R71 与已有工具体验、按高星开源清单补新工具、UI 动效与主题打磨；其他开源项目方向由我按高星/许可证兼容/依赖可控标准挑选。

## 改动文件

- 新增 `app/src/main/java/com/t8rin/imagetoolbox/feature/compare/domain/CompareAnimationParams.kt`（与上游逐字节一致）
- 新增 `.../feature/compare/data/CompareAnimationRenderer.kt`（与上游逐字节一致）
- 新增 `.../feature/audio_cover_extractor/domain/model/AudioCoverResult.kt`（与上游逐字节一致）
- 新增 `.../feature/audio_cover_extractor/data/AndroidAudioCoverRetriever.kt`（适配：去 Hilt/ImageGetter/Compressor/ShareProvider，返回 cacheDir PNG 路径）
- 新增 `media/ImageCompareScreen.kt`、`media/AudioCoverScreen.kt`、`security/ExifCleanScreen.kt`
- 修改 `ui/QfRoutes.kt`、`ui/MainScreen.kt`、`ui/screens/ToolsScreen.kt`（76 → 79 项）
- 修改 `media/ScreenshotFrameScreen.kt`、`media/ImageCutScreen.kt`（保存改 IO 线程 + 恢复默认）
- 修改 `ui/theme/Theme.kt`（20 角色 280ms 色板过渡，关闭动效直接切换）
- 修改 `media/MediaPlayerScreen.kt`（歌词激活行弹簧 + 遵循动效开关）
- 修改 `core/AppVersion.kt`（置顶 R72 公告）、`README.md`、`THIRD_PARTY_NOTICES.md`（第三十三节）
- 新增 `CHANGELOG_v2.6_R72.md`、本报告、`清风工具箱-v2.6-R72-正式包/真机验收清单-v2.6-R72.md`；无新增 Gradle 依赖，许可证沿用 ImageToolbox 副本

## 验证

- 逐字节核对：`CompareAnimationParams.kt`、`CompareAnimationRenderer.kt`、`AudioCoverResult.kt` 与 `/home/user/qf_upstream_r69/ImageToolbox` 对应文件 `diff -q` 一致；`AndroidAudioCoverRetriever.kt` 为去 Hilt 适配版（头注释与 THIRD_PARTY_NOTICES 已注明）。
- 版本锁定：`AppVersion.NAME="2.6"` / `CODE=26`，`app/build.gradle.kts` `versionCode = 26` / `versionName = "2.6"` 未变。
- 工具接线：`ToolsScreen.kt` 工具清单 79 条（R71 76 + 图片对比 / 音频封面提取 / EXIF 隐私清理）；`QfRoutes` 三路由与 `MainScreen` 三个全屏 composable 已注册；搜索 `TOOL_IMAGE_COMPARE` / `TOOL_AUDIO_COVER` / `TOOL_EXIF_CLEAN` 均命中。
- 首轮 `:app:compileReleaseKotlin`（`/home/user/qf_r72_compile1.log`，3m31s FAILED）修复三处：
  1. `AndroidAudioCoverRetriever.kt`：`embeddedPicture ?: frameAtTime` 推断为 `Any`，改为先取 `embeddedPicture: ByteArray?` 解码；为空时再取 `frameAtTime: Bitmap?`；失败返回 `AudioCoverResult.Failure`。
  2. `ImageCompareScreen.kt`：补 `import androidx.compose.ui.graphics.drawscope.drawIntoCanvas`。
  3. `ExifCleanScreen.kt`：`ExifRow.sensitive` 加默认值 `false`。
- 二轮 `:app:compileReleaseKotlin`（`qf_r72_compile2.log`，3m56s）BUILD SUCCESSFUL（仅弃用/非空断言警告）。
- `:app:mergeDexRelease`（`qf_r72_dex1.log`，6m49s）BUILD SUCCESSFUL。
- `:app:assembleRelease -x lintVitalAnalyzeRelease -x lintVitalRelease`（`qf_r72_release1.log`，3m42s）BUILD SUCCESSFUL，签名校验通过。
- 三包校验：aapt2 均为 `com.toolbox.allinone` `versionCode=26` `versionName=2.6`、minSdk 29 / targetSdk 35；apksigner 证书 SHA-256 `8252166e663f787f09aaa61a6319d19b42a533f4dd841b7e96d37dc0e1a6362d`；zip 完整性通过；三包 `assets/licenses/IMAGETOOLBOX_APACHE-2.0.txt` 与 `CRYPTX_MIT.txt` 存在。
- DEX 原始字节检索：三包均含 `CompareAnimationRenderer`、`CompareAnimationParams`、`AudioCoverResult`、`AndroidAudioCoverRetriever`、`ImageCompareScreenKt`、`AudioCoverScreenKt`、`ExifCleanScreenKt`、`图片对比`、`音频封面提取`、`EXIF 隐私清理`、`qingfeng-compare-`、`qingfeng-cover-`、`qingfeng-exif-clean-`。
- SHA-256：arm64 `109b65ba7c60ce038986f5eadf462ee8fbf0850086a69a44f21f1f55dddd807e`（184,001,289B）、universal `83eb55fa16831a2f2ea46591be949d4f7c9c07fdc222958b1274c856e04dab76`（246,164,945B）、x86_64 `5f6a39c2387d423816eaba6c577f1b79fa89d6a78c158d4dfe11c1e1684d8240`（191,210,467B）。

## 未做与风险

- 无真机/模拟器：图片对比动画与拖动帧率、导出、音频封面提取（不同编码/容器）、EXIF 部分清除（JPEG 可写，PNG/WebP 可能抛不支持）与全部清除、主题颜色过渡/歌词弹簧观感尚未真机验证；未执行 JVM 单测、Debug 全量编译与 layoutlib 截图（4GB 构建机限制）。
- 图片对比未移植 GIF 导出（上游依赖外部 t8rin GifEncoder 源码不在仓库内）；仅导出当前分界位置的静态 PNG/JPG。
- EXIF「仅清除 GPS 与设备信息」只移除 AndroidX ExifInterface 可枚举的标准 EXIF 标签；XMP/厂商私有块需用「全部清除并重新编码」。
- 主题色板动画在系统关闭动画或应用关闭动效时直接切换；若设备低端，首次切换可能有一次重组开销。
