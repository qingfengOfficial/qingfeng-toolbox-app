# Round303 · 清风工具箱 R73 开源移植与工具补全报告（2026-12-23）

版本基线：**v2.6 / versionCode 26（永久锁定，不递增）**。本轮对应 `ROUND302_R73_CANDIDATE_LIST_20261223.md` 的 ImageToolbox 1–12 与 Voyage 清单 13–32。

## 1. 本轮实际落地

### 1.1 ImageToolbox 直移（Apache-2.0）
- **#1 渐变生成器**：`feature_gradient_maker` 全套（domain/data/presentation state）复制并适配；新页 `media/GradientMakerScreen.kt`，路由 `tool_gradient_maker`。
- **#2 马赛克拼图**：`feature_photomosaic` 核心算法复制并适配为 `AndroidPhotomosaicMaker.create(...)`；新页 `media/PhotomosaicScreen.kt`，路由 `tool_photomosaic`。
- **#3 图片堆叠**：`feature_image_stacking` 模型复制，依赖的 `BlendingMode`/`Position`/`BlendingModeExt`/`CanvasUtils` 一并复制；`AndroidImageStacker` 适配为直接接收 Bitmap 映射；新页 `media/ImageStackingScreen.kt`，路由 `tool_image_stacking`。
- **#7 快捷设置磁贴**：`service/QfQuickTileService.kt` 4 个 TileService + `AndroidManifest.xml` 注册 + `MainActivity.sanitizeRoute` 白名单；参考上游 `feature/quick-tiles`。
- 兼容工具：`core/data/utils/QfBitmapCompat.kt`（`getSuitableConfig`/`safeConfig`）。
- 工具中心 79 → 86 项（7 项新增：上面 3 项 + 下面 4 项）。

### 1.2 Voyage 开源库直用（Maven Central，Apache-2.0）
- **#25 手机号解析**：`com.googlecode.libphonenumber:libphonenumber:9.0.46` → `texttools/PhoneNumberScreen.kt`，路由 `tool_phone_number`。
- **#24 重复规则 RRULE**：`org.dmfs:lib-recur:0.16.1` → `texttools/RecurRuleScreen.kt`，路由 `tool_recur_rule`。
- **#22 网页正文提取**：`net.dankito.readability4j:readability4j:1.0.8`（排除 `org.slf4j:slf4j-api`，沿用工程本地 2.0.13）→ `texttools/ReadabilityScreen.kt`，路由 `tool_readability`。
- **#23 代码高亮**：`dev.snipme:highlights-jvm:1.0.0`（排除 `kotlinx-coroutines-core-jvm`，避免拉高工程协程核心）→ `texttools/CodeHighlightScreen.kt`，路由 `tool_code_highlight`。

### 1.3 文档与公告
- `AppVersion` 置顶公告 `v2_6_upstream_port_r73_imagetoolbox_voyage_libs_2026_12_23`。
- `README.md` 当前版本段更新为 R73；`CHANGELOG_v2.6_R73.md`；`THIRD_PARTY_NOTICES.md` 第三十四节；`ROUND302` 状态列更新。
- 版本号保持 2.6 / versionCode 26。

## 2. 32 项候选逐项状态

| 编号 | 来源 | 状态 | 说明 |
|---:|---|---|---|
| 1 | ImageToolbox 渐变生成器 | ✅ 已落地 | 源码直移 + 新页 + 路由 |
| 2 | ImageToolbox 马赛克拼图 | ✅ 已落地 | 源码直移 + 新页 + 路由 |
| 3 | ImageToolbox 图片堆叠 | ✅ 已落地 | 模型/算法直移 + 适配层 + 新页 |
| 4 | ImageToolbox 水印 | ◐ 已有基础 | 现有图片工具箱文字水印；未引入 androidwm |
| 5 | ImageToolbox 多帧融合 | ✗ 未做 | 依赖 OpenCV ORB/光流，未引入 OpenCV |
| 6 | ImageToolbox 图片拼接 | ✗ 未做 | 依赖 OpenCV+LightGlue，现有长图拼接覆盖基础场景 |
| 7 | ImageToolbox 快捷磁贴 | ✅ 已落地 | 4 个 TileService + Manifest |
| 8 | ImageToolbox 拼图布局 | ◐ 已有基础 | 现有图片工具箱拼图；未引入 t8rin.collages |
| 9 | R71/R72 工具强化 | ◐ 持续项 | 本轮未额外改 R71/R72 页面 |
| 10 | UI/动效补强 | ◐ 持续项 | 沿用既有主题/动效，本轮未新增 |
| 11 | 权限审计 | ◐ 持续项 | 沿用 PermissionCenter，本轮未新增审计 |
| 12 | 全功能 bug 排查 | ◐ 持续项 | 本轮未做全量 QA |
| 13 | Signalsmith Stretch/Linear | ✗ 未做 | 需 NDK 原生编译 |
| 14 | libebur128 | ◐ 部分覆盖 | 视频工具箱已有 FFmpeg loudnorm；未做独立仪表 |
| 15 | Moodist 环境音 | ✗ 未做 | 未引入自然音库资源 |
| 16 | shazamio-core 音频指纹 | ✅ 已有 | 听歌识曲此前已落地 |
| 17 | YuNet/MODNet/OpenCV | ◐ 部分覆盖 | 现有 Android FaceDetector 构图；未引入模型 |
| 18 | LiteRT | ✗ 未做 | 未引入端侧推理运行时 |
| 19 | sherpa-onnx | ✗ 未做 | 模型体积大，未引入 |
| 20 | ECDICT / 中文词典数据 | ✗ 未做 | 数据量大，未做按需下载方案 |
| 21 | hanzi-writer-data | ✗ 未做 | 授权与数据分发未核对 |
| 22 | Readability4j | ✅ 已落地 | Maven 库直用 + 新页 |
| 23 | highlights | ✅ 已落地 | Maven 库直用 + 新页 |
| 24 | lib-recur | ✅ 已落地 | Maven 库直用 + 新页 |
| 25 | libphonenumber | ✅ 已落地 | Maven 库直用 + 新页 |
| 26 | CyberChef | ◐ 部分覆盖 | 现有加密/编码工具；未引入配方引擎 |
| 27 | AndroidLiquidGlass/backdrop | ◐ 已有基础 | 已有 Haze 真模糊导航；未引入 backdrop |
| 28 | Miuix | ✗ 未做 | 未评估/引入 |
| 29 | XXPermissions | ◐ 已有替代 | 现有 PermissionCenter + 系统权限 API，未引入库 |
| 30 | JmDNS | ✗ 未做 | 未接入现有局域网发现 |
| 31 | Flinger | ◐ 参考 | 仅动效参考，未引入 |
| 32 | markdown-renderer | ◐ 部分覆盖 | 已有 commonmark 0.21.0，未引入该库 |

## 3. 验证记录

- `:app:compileReleaseKotlin`：第 1 次失败（缺依赖/兼容工具、上游 Kotlin 2.5 解构语法）；第 2 次失败（渐变引擎缺 return、示例模板转义、Freq 包名、highlights getter）；第 3 次 **BUILD SUCCESSFUL**（日志 `/home/user/qf_r73_compile3.log`，3m33s）。
- `:app:mergeDexRelease`：**BUILD SUCCESSFUL**（5m39s，72 tasks，日志 `/home/user/qf_r73_dex1.log`）。
- `:app:assembleRelease -x lintVitalAnalyzeRelease -x lintVitalRelease`：**BUILD SUCCESSFUL**（3m44s，115 tasks，日志 `/home/user/qf_r73_release1.log`）；三 ABI APK（arm64-v8a 184,337,741B / universal 246,501,397B / x86_64 191,546,919B）已复制到 `清风工具箱-v2.6-R73-正式包/`。
- 三 ABI APK 校验：
  - aapt2 badging：三包均为 `com.toolbox.allinone`、versionCode 26、versionName 2.6、minSdk 29、targetSdk 35。
  - apksigner：三包验证通过，证书 SHA-256 均为 `8252166e663f787f09aaa61a6319d19b42a533f4dd841b7e96d37dc0e1a6362d`。
  - zip 完整性：`unzip -tq` 三包无错误；含 `assets/licenses/IMAGETOOLBOX_APACHE-2.0.txt` 与 `CRYPTX_MIT.txt`。
  - DEX 原始字节检索（每包 DEX 116,793,824B）：7 个新页面类、4 个 Tile 类、3 个上游引擎类、4 个 Maven 库入口类及 7 项中文工具名/4 组导出前缀全部命中。
  - Manifest xmltree：4 个 TileService、`BIND_QUICK_SETTINGS_TILE`、`QS_TILE` 与中文 label 均存在。
- SHA-256：arm64 `ff1f6bcc1dd60d67afdb8c98edc78dc63683715dec438c19b6302741f15e423c`；universal `49dcdb909c6cae69bd95db62a208f35884898d33f52a09837f56f13bb67e08e2`；x86_64 `caa8c32e4857f8393435a0f79127097d9657183701a8b947b00b0cb2a525f3c5`。
- 未执行：真机/模拟器安装、JVM 单测、Debug 全量、layoutlib 截图。
