# 清风工具箱 v2.6 · R73 变更记录（2026-12-23）

> 版本号仍为 **2.6 / versionCode 26**，不递增。本轮按用户“全部做完”的指示，完成 ImageToolbox 候选清单中可轻量直移的模块，并把 Voyage 开源清单里 4 个可直接以 Maven 库接入的工具落地；重型原生/模型/大数据项如实列在“未做与局限”里，不虚构移植。

## 一、ImageToolbox 上游源码直移（Apache-2.0）

上游本地路径：`/home/user/qf_upstream_r69/ImageToolbox`；沿用 `licenses/ImageToolbox-Apache-2.0.txt` 与 `app/src/main/assets/licenses/IMAGETOOLBOX_APACHE-2.0.txt` 许可副本。

### 1. 渐变生成器（工具中心 → 设计）
- 复制上游 `core/domain/model/GradientType.kt`、`IntegerSize.kt`、`feature/gradient-maker/domain/{GradientState,GradientMaker,GradientType,MeshGradientState}.kt`、`presentation/components/UiGradientState.kt`。
- 适配 `feature/gradient_maker/data/AndroidGradientMaker.kt`：保留线性/径向/扫描 shader 构建、网格渐变细分（cubic 插值）与 Canvas 绘制；去掉 Hilt `@Inject`/`DispatchersHolder`，改为 `internal object` 直接绘制 Bitmap；上游 Kotlin 2.5 name-based destructuring（`for ([y, element] ...)`）改写为位置解构 `(y, element)` 以适配本工程 Kotlin 2.4.21。
- 新增 `core/data/utils/QfBitmapCompat.kt` 提供 `getSuitableConfig()` 与非 HARDWARE `safeConfig`，替代上游 coil3 BitmapUtils。
- 新页面 `media/GradientMakerScreen.kt`：类型（线性/径向/扫描/网格）、起止色 `#RRGGBB`、6 套配色预设、角度 0–360°、平铺（Clamp/Repeated/Mirror）、网格 2×2–4×4 随机控制点、4 种尺寸（1024²/1920×1080/1080×1920/2048²）、最长边 480px 实时预览、PNG/JPG95 导出（SAF，`qingfeng-gradient-时间戳`）。

### 2. 马赛克拼图（工具中心 → 设计）
- 复制上游 `feature/photomosaic/domain/{AdaptiveTileLayout,PhotomosaicMaker,PhotomosaicParams,TileMatcher}.kt`；适配 `data/AndroidPhotomosaicMaker.kt`：去掉 Hilt/调度器注入，新增 `suspend fun create(target, tileImages, params, preview, onProgress)`，保留 `outputSize()`、`AdaptiveTileLayout.create`、逐格平均 Lab 色与细节匹配、颜色混合与重复距离约束、预览/输出尺寸逻辑；进度回调去掉逐块主线程切换，由页面用 Handler 回到主线程更新。
- 新页面 `media/PhotomosaicScreen.kt`：主图最长边 1600px、素材瓦片最多 20 张且每张缩到 192px 控内存；网格列数 10–100、颜色混合 0–60%、重复距离 0–10；预览/标准/高清三档（输出最长边 4096×0.22/0.5/0.85）；生成预览与导出 PNG（SAF，`qingfeng-mosaic-时间戳.png`），显示 `已处理/总格数`。

### 3. 图片堆叠（工具中心 → 设计）
- 复制上游 `feature/image-stacking/domain/{StackImage,StackingParams}.kt`，以及其依赖的 `core/domain/image/model/BlendingMode.kt`（29 种混合模式）、`core/domain/model/Position.kt`、`core/data/image/utils/{BlendingModeExt,CanvasUtils}.kt`。
- 适配 `data/AndroidImageStacker.kt`：保留逐层 `Canvas.drawBitmap`、缩放类型（None/Fill/Fit/FitWidth/FitHeight/Crop，Crop 居中裁剪）、混合模式 Paint、位置对齐与透明度；去掉 Hilt/ImageGetter/ImageScaler，改为直接接收 `uri -> Bitmap` 映射，`Scale` 用原生 `Bitmap.createScaledBitmap` + 居中裁剪实现。
- 新页面 `media/ImageStackingScreen.kt`：一次多选最多 8 张（载入后缩到最长边 1600px），按选择顺序从底层到顶层叠放；8 种混合（正常/正片叠底/滤色/叠加/变亮/变暗/差值/相加）、4 种缩放（适应/填充/居中裁剪/宽度对齐）、5 种对齐（居中/四角）、透明度 5%–100%（最底层固定 SrcOver + 100%）；输出尺寸（首图原尺寸≤2048 / 宽1080 / 方形1440 / 长边2048）；最长边 640px 自动预览、PNG 透明底导出（SAF，`qingfeng-stack-时间戳.png`）。

### 4. 快捷设置磁贴（系统通知栏）
- 参考上游 `feature/quick-tiles` 的 `QuickTile : TileService` + `startActivityAndCollapse` 结构，新增 `service/QfQuickTileService.kt`：
  - `QfOpenAppTile`（打开主界面）、`QfGradientTile`（渐变生成器）、`QfPhotomosaicTile`（马赛克拼图）、`QfImageStackingTile`（图片堆叠）。
  - Android 14+（API 34）调用 `startActivityAndCollapse(PendingIntent)`，旧版调用 `startActivityAndCollapse(Intent)`；通过 `com.toolbox.allinone.widget.ROUTE` extra 直达工具页，并在 `MainActivity.sanitizeRoute()` 白名单加入 7 个 R73 新路由。
- `AndroidManifest.xml` 注册 4 个 `TileService`（`BIND_QUICK_SETTINGS_TILE` 权限、`QS_TILE` intent-filter、`android:exported="true"`）。

## 二、Voyage 开源清单：4 个 Maven 库直用（均为 Apache-2.0）

在 `app/build.gradle.kts` 新增 4 个来自 Maven Central 的依赖；不复制上游源码，仅调用其公开 API：

### 5. 手机号解析（工具中心 → 文本）· `com.googlecode.libphonenumber:libphonenumber:9.0.46`
- 新页面 `texttools/PhoneNumberScreen.kt`：默认地区 CN/HK/TW/US/JP/GB/SG/AU 快捷选择 + 自定义两位地区码；解析失败按 `NumberParseException` 给出中文原因；结果展示有效性、E.164、国际、国内、RFC3966、归属地区与区号、号码类型（手机/固话/免费/付费/VoIP 等）、国家码、国内有效号码、该地区示例号码，全离线。

### 6. 重复规则 RRULE（工具中心 → 文本）· `org.dmfs:lib-recur:0.16.1`
- 新页面 `texttools/RecurRuleScreen.kt`：DTSTART 文本（支持 `2026-12-23 09:00` 与 `20261223T090000` 归一化）、RRULE 输入（可省 `RRULE:` 前缀）、7 套预设（每天/工作日/每周一三五/每两周周五/每月最后一天/每年生日/每季度首日）；`RecurrenceRule.iterator()` 展开 5–100 条，逐行显示 `yyyy-MM-dd HH:mm 周X`；无限规则截断并提示剩余未列。

### 7. 网页正文提取（工具中心 → 文本）· `net.dankito.readability4j:readability4j:1.0.8`
- 新页面 `texttools/ReadabilityScreen.kt`：仅允许 `http/https` URL，OkHttp（连接 15s/读取 20s，桌面 UA，HTML 上限 4MB）抓取后交给 `Readability4J(finalUrl, html).parse()`；展示标题、作者、来源域名、摘要、正文字数、HTML 大小与最终 URL；正文可选中复制（ClipboardManager）或导出 TXT（SAF，`qingfeng-article-时间戳.txt`）。

### 8. 代码高亮（工具中心 → 文本）· `dev.snipme:highlights-jvm:1.0.0`
- 新页面 `texttools/CodeHighlightScreen.kt`：Kotlin/Java/Python/JavaScript/Rust/Go/Shell 7 种语言与示例；`Highlights.Builder().code().language().theme()` 输出 `ColorHighlight`/`BoldHighlight`，映射为 Compose `AnnotatedString`；深/浅主题（darcula true/false）、12000 字符上限、等宽可选中预览。依赖排除了 `kotlinx-coroutines-core-jvm`，避免把工程的协程核心从 1.7.3 拉到 1.9.0。

## 三、接线与文档

- `QfRoutes` 新增 `TOOL_GRADIENT_MAKER` / `TOOL_PHOTOMOSAIC` / `TOOL_IMAGE_STACKING` / `TOOL_PHONE_NUMBER` / `TOOL_RECUR_RULE` / `TOOL_READABILITY` / `TOOL_CODE_HIGHLIGHT`；`MainScreen` 注册 7 个全屏 composable；`ToolsScreen` 工具数 79 → 86。
- `AppVersion` 新增置顶公告 `v2_6_upstream_port_r73_imagetoolbox_voyage_libs_2026_12_23`；README、THIRD_PARTY_NOTICES 第三十四节、ROUND302 候选状态表同步更新。
- 版本号保持 `2.6 / versionCode 26`，不递增。

## 四、未做与局限（如实说明）

- ImageToolbox 候选 4（图片水印）、8（拼图布局）已有「图片工具箱」文字水印与拼图基础能力，未再重复引入 `androidwm`/`t8rin.collages` 外部模板库；候选 5 多帧融合（OpenCV ORB/光流）、6 图片拼接（OpenCV+LightGlue）依赖重，未引入 OpenCV/LightGlue，未移植；候选 9–12 为持续项，本轮未做额外独立审查。
- Voyage 清单中 13（Signalsmith Stretch/Linear NDK）、14（libebur128 独立仪表，视频工具箱已有 FFmpeg loudnorm 选项）、15（Moodist 音库）、17（YuNet/MODNet/OpenCV 模型）、18（LiteRT）、19（sherpa-onnx）、20（ECDICT/中文词典大数据）、21（hanzi-writer-data 笔顺数据与授权核对）、30（JmDNS 接入现有局域网发现）本轮未引入；16 听歌识曲已在此前落地；22/23/24/25 本轮已落地；26 CyberChef 由既有加密/编码工具覆盖部分能力；27/28 液态玻璃已有 Haze 真模糊，未引入 backdrop/Miuix；29 XXPermissions 未引入，工程继续使用现有 PermissionCenter 与系统权限 API；31 Flinger 仅作动效参考；32 markdown-renderer 未引入，工程已有 commonmark 0.21.0。
- 无真机/模拟器：渐变/拼图/堆叠的内存与导出耗时、4 个快捷磁贴在 ColorOS/OriginOS 等系统的可用性、libphonenumber 部分地区号码判断、lib-recur 复杂规则、readability4j 真实站点兼容与编码、highlights 依赖是否与工程协程/序列化运行时冲突，均待真机验证。
- 未运行 JVM 单测、Debug 全量编译与 layoutlib 截图。
