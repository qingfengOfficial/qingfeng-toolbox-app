# 清风工具箱 v2.6 · R74 变更记录（2026-12-23）

> 版本号仍为 **2.6 / versionCode 26**，不递增。本轮继续按 ImageToolbox / Voyage 开源清单推进：直接移植拼图库 `lib/collages` 与 `feature/watermarking` 参数模型，使用工程现有 FFmpeg `ebur128` 滤镜补齐 Voyage #14 独立响度计。

## 一、ImageToolbox 上游源码直移（Apache-2.0）

上游本地路径：`/home/user/qf_upstream_r69/ImageToolbox`；沿用 `licenses/ImageToolbox-Apache-2.0.txt` 与 `app/src/main/assets/licenses/IMAGETOOLBOX_APACHE-2.0.txt` 许可副本。

### 1. 模板拼图（工具中心 → 设计）· `lib/collages` 全套直移
- 复制上游 `lib/collages/src/main/java/com/t8rin/collages/**`（49 个 Kotlin 源文件，保持 `com.t8rin.collages` 包名与全部版权头）：布局目录解析/缓存（`CollageLayoutStore`、`CollageLayoutParser`、`CollageCatalogReader`）、5000+ 模板、布局定义/槽位/遮罩/过渡模型、几何与手势（`FramePhotoLayout`、`FrameImageView`、`MultiTouchHandler`、`CollageTouchDispatcher`、句柄系统）与 `Collage` / `CollageTypeSelection` Compose 入口均原样保留。
- 资源按上游 `PackCollagesTask` 的格式复现：把仓库内 `layouts.xz`（40MB 解压 JSON 目录）重新打包为 `app/src/main/assets/collages/layouts_1.xz`、`layouts_2.xz`、`layouts_3.xz`、`layouts_4.xz`、`layouts_5.xz`、`layouts_10.xz`、`layouts_100.xz`（共约 4.5MB），并逐组校验模板数与上游 `CollageLayoutStore.counts` 完全一致（1:318、2:452 … 100 组）。
- 适配层（仅 3 个文件）：
  - `config/CollageConstants.kt`：去掉 coil3 `ImageRequest` 依赖，保留 `MAX_IMAGE_COUNT=100` 与 Application 上下文持有；`ToolboxApp.onCreate()` 调用 `CollageConstants.init(this)`。
  - `image/ImageDecoder.kt`：coil3 解码替换为 `BitmapFactory` + 32MB `LruCache`，保留 `sourceMaxDimension` / `decodeFileToBitmap` 签名，并补 EXIF 方向校正与缓存清理。
  - `view/FrameImageView.kt`：`AppCompatImageView` 改为标准 `ImageView`，避免新增 appcompat 依赖。
- 上游 Kotlin 2.5 name-based destructuring（`val [a,b] =`、`for ([a,b] in ...)`、`mapIndexed { i, [x,y] -> }`）统一改写为位置解构，适配本工程 Kotlin 2.4.21（共 11 处，涉及 9 个文件）。
- 新页面 `media/CollageMakerScreen.kt`：2–9 张选图（超 9 张提示并截断，清空解码缓存重置画布）；`CollageTypeSelection` 按张数展示对应模板并实时显示数量；1:1 / 4:5 / 3:4 / 16:9 / 9:16 五种画布比例；5 种底色；格间距 0–24、圆角 0–48；`Collage` 预览支持单指拖动、双指缩放/旋转；点击导出后由 `FramePhotoLayout.createImage(2f)` 生成约 2× 预览尺寸的 PNG 并经 SAF 保存（`qingfeng-collage-时间戳.png`）。

### 2. 图片数字水印（工具中心 → 设计）· `feature/watermarking` + androidwm
- 原样复制上游 `domain/{WatermarkParams,HiddenWatermark,WatermarkApplier}.kt`；`WatermarkParams.kt` 仅把上游 `FontType?` 替换为 `android.graphics.Typeface? = null`，字段名与默认值不变。
- 新增 `data/QfWatermarkApplier.kt`：保留上游 `AndroidWatermarkApplier` 的 `WatermarkBuilder.create / loadWatermarkText / loadWatermarkImage / setTileMode / setBlendMode|setPorterDuffMode / setInvisibleWMListener` 与 `WatermarkDetector` 流程，以及 `drawStamp` 的位置/内边距/混合模式绘制；去掉 Hilt、`ImageGetter`、`ImageScale`、`ImageShareProvider`、`RoundedCornersTransformation`，改为直接传入 `Bitmap`；隐藏水印检测结果图片写入 `cacheDir/watermark_detect/` 并返回 `file://` 路径。
- 新依赖：`com.github.T8RIN.ImageToolboxLibs:androidwm:9.0.0`（JitPack，Apache-2.0，原生 `libWatermark.so` 覆盖 arm64-v8a / armeabi-v7a / x86_64）。上游 AAR 的 `aar-metadata.properties` 标记 `minCompileSdk=37` 且要求 core library desugaring，但类只引用 `androidx.annotation` 与 Android 基础 API；本工程 `compileSdk=36`，因此下载 AAR 后仅修改该元数据文件为 `minCompileSdk=29`、`coreLibraryDesugaringEnabled=false`，放入 `app/libs/androidwm-9.0.0-qf.aar` 并以本地 AAR 引入；不引入 JitPack 传递依赖（kotlin-stdlib / coroutines / core-ktx），不改 compileSdk/targetSdk/minSdk。许可副本 `licenses/ANDROIDWM_APACHE-2.0.txt` 与 `app/src/main/assets/licenses/ANDROIDWM_APACHE-2.0.txt`。
- 新页面 `media/WatermarkStudioScreen.kt`：
  - **文字水印**：5 种颜色、字号 0.02–0.8、透明度 5–100%、旋转 0–360°、平铺开关、非平铺时水平/垂直偏移 0–100%、6 种混合模式（正常/正片叠底/滤色/叠加/变亮/变暗）。
  - **Logo 水印**：选图载入并缩到最长边 512px，Logo 比例 5%–80%，同样支持透明度/旋转/平铺/偏移/混合模式。
  - **隐藏写入**：把文字写入像素；可切换 LSB 低位或 FFT 频域（`DigitalParams(isInvisible=true, isLSB=...)`），导出 PNG；提示有损压缩/缩放会破坏水印。
  - **隐藏检测**：对完整底图运行 `WatermarkDetector`，优先还原隐藏图片到预览，其次显示隐藏文字。
  - 选图后按完整底图（≤800 万像素）载入，预览缩到最长边 960px；参数变化 380ms 防抖自动重算预览（序号丢弃过期结果）；导出时按完整底图重算并经 SAF 保存 `qingfeng-watermark|logo|hidden-*.png`。

## 二、Voyage 清单 #14：音频响度计（EBU R128 / ITU-R BS.1770）

- 新增 `media/audio/LoudnessAnalyzer.kt`：复用工程现有 `ffmpeg-kit-full`，执行 `ffmpeg -hide_banner -nostats -i <input> -vn -filter_complex ebur128=peak=true -f null -`，解析 Summary 中的 Integrated loudness（LUFS）、Threshold（LUFS）、LRA（LU）、True peak（dBFS）；带进度回调、取消时 `FFmpegKit.cancel`、分析后删除 `audio_toolkit` 缓存副本；未新增原生库或 Gradle 依赖。
- 新页面 `media/audio/LoudnessMeterScreen.kt`：选音频后自动分析并显示进度条；结果卡显示大号 Integrated LUFS、-40…0 LUFS 刻度条、文件时长/大小；True Peak / LRA / Threshold / 文件大小四格指标；-14 LUFS（流媒体）/ -16 LUFS（播客）/ -23 LUFS（广播）目标切换与差值提示；真峰值 > -1.0 dBFS 给出转码削峰风险提示；底部展示 ebur128 原始 Summary。

## 三、接线与文档

- `QfRoutes` 新增 `TOOL_COLLAGE_MAKER` / `TOOL_WATERMARK_STUDIO` / `TOOL_LOUDNESS_METER`；`MainScreen` 注册 3 个全屏 composable；`MainActivity.sanitizeRoute()` 白名单同步；`ToolsScreen` 工具数 86 → 89。
- `AppVersion` 新增置顶公告 `v2_6_upstream_port_r74_collage_watermark_loudness_2026_12_23`；`README.md`、`THIRD_PARTY_NOTICES.md` 第三十五节、`reports/ROUND302_R73_CANDIDATE_LIST_20261223.md`（#4/#8/#14 状态）同步更新。
- 版本号保持 `2.6 / versionCode 26`，不递增。

## 四、未做与局限（如实说明）

- ImageToolbox 候选 5（多帧融合，OpenCV ORB/光流）与 6（图片拼接，OpenCV + LightGlue）仍因 OpenCV/LightGlue 依赖体积与构建成本未引入，未移植；候选 9–12 为持续项，本轮仅做与新增功能直接相关的静态检查。
- Voyage 清单中 13（Signalsmith Stretch/Linear NDK）、15（Moodist 自然音库）、17–21（YuNet/MODNet/OpenCV、LiteRT、sherpa-onnx、离线词典与笔顺大数据）、28（Miuix）、30（JmDNS 接入现有局域网发现）本轮仍未引入；26/27/29/31/32 维持既有替代或参考状态。
- 模板拼图单次限制 9 张以控制手机内存（上游目录支持到 100 张）；上游 `lib/collages` 的 `layouts_*.xz` 资源由仓库内 `layouts.xz` 按 `PackCollagesTask` 规则重新打包，未运行上游 instrumentation 测试。
- 图片水印：上游 `androidwm` AAR 以 compileSdk 37 / Java 21 字节码发布，本工程仅调整其 AAR 元数据并在 compileSdk 36 下编译打包，尚未真机实测隐藏水印在缩放/JPEG 压缩后的存活率；FFT 依赖 `libWatermark.so`，三个 ABI 由本工程现有拆分规则处理。
- 无真机/模拟器：模板拼图手势与导出耗时、隐藏水印写入/检测、响度计对长音频（>10 分钟）的耗时与解析边界均待真机验证；未运行 JVM 单测、Debug 全量编译与 layoutlib 截图。
