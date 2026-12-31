# Round304 · 清风工具箱 R74 开源移植报告（2026-12-23）

版本基线：**v2.6 / versionCode 26（永久锁定，不递增）**。本轮从 `ROUND302_R73_CANDIDATE_LIST_20261223.md` 剩余候选中选择 3 项可控且无需大体积原生/模型依赖的能力：ImageToolbox #4 图片水印、ImageToolbox #8 模板拼图、Voyage #14 音频响度计。

## 1. 本轮实际落地

### 1.1 ImageToolbox `lib/collages` 全套直移 → 模板拼图（#8）
- 上游源码：`/home/user/qf_upstream_r69/ImageToolbox/lib/collages/src/main/java/com/t8rin/collages/**` 共 49 个 Kotlin 文件原样复制到 `app/src/main/java/com/t8rin/collages/**`，保留 Apache-2.0 版权头、原包名、布局解析/缓存/几何/多指手势/句柄/`Collage`/`CollageTypeSelection` 全部实现。
- 模板资源：按上游 `PackCollagesTask` 规则把仓库 `layouts.xz`（内含 `layouts_1.json … layouts_100.json`）重新打包为 `app/src/main/assets/collages/layouts_{1,2,3,4,5,10,100}.xz`（目录分组 `[1],[2],[3],[4],[5],[6..10],[11..100]`，与 `CollageLayoutStore.catalogFile` 命名一致），逐组自校验模板数与上游 `CollageLayoutStore.counts` 完全一致（共 5000+ 模板）。
- 仅 3 个适配文件：
  - `config/CollageConstants.kt`：去除 coil3 `ImageRequest` 依赖，保留 `MAX_IMAGE_COUNT=100` 与 `init(context)`；`ToolboxApp.onCreate()` 中初始化 Application 上下文。
  - `image/ImageDecoder.kt`：coil3 解码 → `BitmapFactory` `inSampleSize` 两段解码 + `sourceMaxDimension` + 32MB `LruCache`（保留 `decodeFileToBitmap(context, uri, size, cache)` 签名），补 EXIF 方向矩阵校正。
  - `view/FrameImageView.kt`：`AppCompatImageView` → 标准 `ImageView`，不新增 appcompat 依赖。
- Kotlin 2.4.21 兼容：上游 Kotlin 2.5 name-based destructuring 全部改成位置解构（`for ([a,b] in ...)`、`val [a,b] = ...`、`mapIndexed { index, [a,b] -> }`），涉及 `CollageHandleBounds`、`FramePhotoLayout` 等 9 个文件共 11 处。
- 新页面 `media/CollageMakerScreen.kt`（路由 `tool_collage_maker`，工具名「模板拼图」）：
  - 选 2–9 张图片（上游目录支持 100，本页限 9 控内存；超过 9 张自动截断并提示）；
  - `CollageTypeSelection` 横滑模板列表按张数加载对应模板，显示当前模板数；
  - 5 种画布比例（1:1 / 4:5 / 3:4 / 16:9 / 9:16）、5 种底色、格间距 0–24、圆角 0–48；
  - `Collage` 拖拽 / 双指缩放旋转实时预览；导出经 `FramePhotoLayout.createImage(2f)` 生成约 2× 预览尺寸 PNG，经 SAF 保存。

### 1.2 ImageToolbox `feature/watermarking` + androidwm 9.0.0 → 图片数字水印（#4）
- 原样复制上游 `feature/watermarking/domain/{WatermarkParams,HiddenWatermark,WatermarkApplier}.kt`；`WatermarkParams.kt` 仅把 `FontType?` 替换为 `android.graphics.Typeface? = null`，其余字段、`WatermarkingType`、`DigitalParams` 原样保留。
- `data/QfWatermarkApplier.kt` 适配上游 `AndroidWatermarkApplier`：保留 `WatermarkBuilder.create/loadWatermarkText/loadWatermarkImage/setTileMode/setBlendMode/setPorterDuffMode/setInvisibleWMListener`、`WatermarkDetector`、`WatermarkText`、`WatermarkImage` 流程；去掉 Hilt、`ImageGetter`、`ImageScale`、`ImageShareProvider`、`RoundedCornersTransformation`，改为直接接收/返回 `Bitmap`；隐藏检测到的图片写入 `cacheDir/watermark_detect/detected_*.png`；可见文字/Logo 水印复用上游 `drawStamp` 绘制（偏移、内边距、混合模式、旋转）。
- 依赖适配（**踩坑**）：JitPack `com.github.T8RIN.ImageToolboxLibs:androidwm:9.0.0` 的 AAR 元数据声明 `minCompileSdk=37` 且 `coreLibraryDesugaringEnabled=true`，而本工程 `compileSdk=36`，直接引入会在 `checkReleaseAarMetadata` 失败。检查 `classes.jar` 确认它只依赖 `androidx.annotation`（ColorInt/DrawableRes/FloatRange/NonNull/Nullable/RequiresApi）与 Android 基础 API，因此解包 AAR、只把 `META-INF/com/android/build/gradle/aar-metadata.properties` 改为 `minCompileSdk=29`、`coreLibraryDesugaringEnabled=false`，重新 zip 为 `app/libs/androidwm-9.0.0-qf.aar` 以 `implementation(files("libs/androidwm-9.0.0-qf.aar"))` 引入；避免 JitPack 传递的 kotlin-stdlib 2.5 / coroutines 1.11 / core-ktx 1.20 与工程版本冲突；未改 compileSdk/targetSdk/minSdk。AAR 保留 `jni/{arm64-v8a,armeabi-v7a,x86_64}/libWatermark.so`。
- 新页面 `media/WatermarkStudioScreen.kt`（路由 `tool_watermark_studio`，工具名「图片数字水印」）：
  - 文字水印：5 色、字号 2%–80%、透明度 5%–100%、旋转 0–360°、平铺、非平铺时 X/Y 偏移 0%–100%、6 种混合模式（正常/正片叠底/滤色/叠加/变亮/变暗）；
  - Logo 水印：选图缩到最长边 512px，Logo 比例 5%–80%，其余参数同上；
  - 隐藏写入：文字写进像素，可选 LSB 低位或 FFT 频域，导出 PNG；
  - 隐藏检测：运行 `WatermarkDetector`，优先还原隐藏图片，其次隐藏文字；
  - 导入后保留完整底图（≤800 万像素）用于导出/检测，预览缩到最长边 960px；参数变化 380ms 防抖自动重算（序号丢弃过期结果，取消时重置忙碌状态）；导出按完整底图重算并经 SAF 保存 `qingfeng-watermark|logo|hidden-*.png`。

### 1.3 Voyage #14 音频响度计（EBU R128 / ITU-R BS.1770）
- 不新增原生库：复用工程已有 `ffmpeg-kit-full`，新增 `media/audio/LoudnessAnalyzer.kt`：`AudioToolkitEngine.prepare` 把音频复制到 `cacheDir/audio_toolkit`，调用 `FFmpegKit.executeWithArgumentsAsync(["-hide_banner","-nostats","-i",path,"-vn","-filter_complex","ebur128=peak=true","-f","null","-"])`，从输出 Summary 解析 `I: x LUFS`（Integrated）、`Threshold: x LUFS`、`LRA: x LU`、`True peak: Peak: x dBFS`；支持进度回调与取消（`FFmpegKit.cancel`），结束删除临时文件。
- 新页面 `media/audio/LoudnessMeterScreen.kt`（路由 `tool_loudness_meter`，工具名「音频响度计」）：选音频自动分析；进度条；Integrated LUFS 大号数值 + -40…0 LUFS 刻度条；-14 LUFS（流媒体）/ -16 LUFS（播客）/ -23 LUFS（广播）目标切换与差值；True Peak / LRA / Threshold / 文件大小四格指标；真峰值 > -1.0 dBFS 时提示转码削波风险；底部展示 ebur128 原始摘要。

### 1.4 接线、公告与文档
- `ui/QfRoutes.kt`：新增 `TOOL_COLLAGE_MAKER="tool_collage_maker"`、`TOOL_WATERMARK_STUDIO="tool_watermark_studio"`、`TOOL_LOUDNESS_METER="tool_loudness_meter"`；`ui/MainScreen.kt` 注册 3 个全屏 composable；`MainActivity.sanitizeRoute()` 白名单加入三条；`ui/screens/ToolsScreen.kt` 新增 3 个 ToolItem，工具数 86 → 89。
- `core/AppVersion.kt`：置顶公告 `v2_6_upstream_port_r74_collage_watermark_loudness_2026_12_23`；版本号保持 2.6 / 26。
- 文档：`README.md`、`CHANGELOG_v2.6_R74.md`、`THIRD_PARTY_NOTICES.md` 第三十五节、`licenses/ANDROIDWM_APACHE-2.0.txt` + asset 副本、`reports/ROUND302_R73_CANDIDATE_LIST_20261223.md`（#4/#8/#14 标 ✅）。

## 2. 本轮未做（如实说明）
- ImageToolbox #5 多帧融合（OpenCV ORB/光流）、#6 图片拼接（OpenCV + LightGlue）：未引入 OpenCV/LightGlue，仍未移植。
- Voyage #13 Signalsmith Stretch/Linear NDK、#15 Moodist 自然音库、#17–21 模型/大数据（YuNet/MODNet/OpenCV、LiteRT、sherpa-onnx、ECDICT、hanzi-writer-data）、#28 Miuix、#30 JmDNS：本轮仍未引入；#26/27/29/31/32 维持既有替代或参考状态。
- 模板拼图单次限制 9 张以控制内存（上游支持 100 张）；隐藏水印的缩放/JPEG 存活率、拼图手势/导出手感、长音频响度分析均待真机验证。
- 无真机/模拟器：未做 instrumentation/UI 自动化测试与真机截图；未跑 Debug 全量编译。

## 3. 构建与校验记录

### 3.1 构建（4GB 云构建机，Gradle 全程串行 `--max-workers=1 --no-daemon`）
- `:app:compileReleaseKotlin` 第 1 次失败：`checkReleaseAarMetadata` 报 androidwm 9.0.0 要求 `minCompileSdk=37` 且 `coreLibraryDesugaringEnabled=true` → 改为本地 `app/libs/androidwm-9.0.0-qf.aar`（仅改 AAR metadata，见 1.2）。
- `:app:compileReleaseKotlin` 第 2 次失败：`CollageHandleBounds.kt:35`、`FramePhotoLayout.kt:746` 两处 name-based destructuring 语法残留 → 改为位置解构。
- `:app:compileReleaseKotlin` 第 3 次成功（3m48s，日志 `/home/user/qf_r74_compile3.log`，仅 `BrandingWatermark` 等图标 deprecated 警告）。
- 随后修复 `WatermarkStudioScreen` 预览防抖在参数清空/取消时 `previewBusy` 可能不重置的问题，第 4 次 `:app:compileReleaseKotlin` 成功（3m19s，日志 `/home/user/qf_r74_compile4.log`，仅 1 条 `BrandingWatermark` deprecated 警告）。
- `:app:assembleRelease -x lintVitalAnalyzeRelease -x lintVitalRelease` 成功（6m33s，日志 `/home/user/qf_r74_release1.log`，`isMinifyEnabled=false`）；输出三 ABI：`app-arm64-v8a-release.apk` 187MB、`app-universal-release.apk` 247MB、`app-x86_64-release.apk` 194MB。

### 3.2 正式包（`清风工具箱-v2.6-R74-正式包/`，6 件）
| 文件 | 大小 | SHA-256 |
|---|---:|---|
| `qingfeng-kit-2.6-r74-arm64-v8a.apk` | 187M | `e54fce93580a09e0327d3f3b73977a16d4188ff3fb42270dd8e1eb3e391542ea` |
| `qingfeng-kit-2.6-r74-universal.apk` | 247M | `0a56a2d101a61411d7d8d52c36dcc35bc7b370c4db0f38634bed5880a404a0d7` |
| `qingfeng-kit-2.6-r74-x86_64.apk` | 194M | `646016ef37b86724edbce5d699e1befce87496048240766508dd8fd58d42f80b` |
| `SHA256SUMS.txt` / 发布说明 / 真机验收清单 | — | — |

### 3.3 APK 静态校验（aapt2 / apksigner / unzip / DEX 字节检索）
- `aapt2 dump badging`：三包均为 `package com.toolbox.allinone versionCode=26 versionName=2.6`、`minSdkVersion=29`、`targetSdkVersion=35`、`compileSdkVersion=36`。
- `apksigner verify --print-certs`（arm64）：证书 SHA-256 `8252166e663f787f09aaa61a6319d19b42a533f4dd841b7e96d37dc0e1a6362d`，与 R69–R73 一致，可覆盖安装。
- 原生库：arm64 包含 `lib/arm64-v8a/libWatermark.so`（273,992 B）；x86_64 包含 `lib/x86_64/libWatermark.so`（272,432 B）；universal 包含 arm64/armeabi-v7a/x86_64 三个 `libWatermark.so`（与 AAR 内字节数一致）。
- 拼图资源：三包均含 `assets/collages/layouts_{1,2,3,4,5,10,100}.xz` 共 7 个，体积与源码 assets 一致（893,264 / 465,232 / 1,539,820 / 751,772 / 308,512 / 336,736 / 164,864 B）。
- DEX 检索（arm64 `classes*.dex`）：确认存在 `Lcom/toolbox/allinone/media/CollageMakerScreenKt;`、`Lcom/toolbox/allinone/media/WatermarkStudioScreenKt;`、`Lcom/toolbox/allinone/media/audio/LoudnessMeterScreenKt;`、`Lcom/toolbox/allinone/media/audio/LoudnessAnalyzer;`、`Lcom/t8rin/imagetoolbox/feature/watermarking/data/QfWatermarkApplier;`、`Lcom/t8rin/imagetoolbox/feature/watermarking/domain/WatermarkParams;`、`HiddenWatermark`、`Lcom/t8rin/collages/components/CollageKt;`、`CollageTypeSelectionKt`、`Lcom/t8rin/collages/layout/CollageLayoutStore;`、`Lcom/t8rin/collages/view/FramePhotoLayout;`、`Lcom/watermark/androidwm/WatermarkBuilder;`、`WatermarkDetector`、`WatermarkImage`、`WatermarkText`；字符串 `ebur128=peak=true`、`tool_collage_maker`、`tool_watermark_studio`、`tool_loudness_meter`、`v2_6_upstream_port_r74_collage_watermark_loudness_2026_12_23`、`模板拼图`、`图片数字水印`、`音频响度计` 均命中。
- 说明：以上仅证明编译、打包、签名与资源/类已正确进入 APK；无真机/模拟器安装运行验证。

## 4. 风险与后续
- 模板拼图首次加载需解压约 40MB 模板 JSON 到 cache（`collage_layouts`），尚未实测低端机首次加载耗时与内存；单次最多 9 张为主动限制。
- 隐藏水印依赖 `libWatermark.so`（LSB 路径在 Java 层，FFT 路径走 native）；不同 ABI 和真机上的稳定性、JPEG/缩放后检测率未实测；检测到图片写入 `cacheDir/watermark_detect`，未做清理策略。
- `androidwm` AAR 以 Java 21 字节码发布，本工程 D8（`dexBuilderRelease`/`mergeDexRelease`）已成功处理且 `assembleRelease` 成功；运行时若出现 `NoClassDefFoundError`/native 加载异常需优先排查 ABI 与 `System.loadLibrary`。
- 响度计依赖 FFmpeg 执行长文件分析，耗时与进度回调频率未在真机测量；静音文件 `-inf LUFS` 会进入“未解析到响度摘要”错误提示。
