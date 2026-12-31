# Round300 · 清风工具箱 v2.6 R71：上游源码直移（ImageToolbox 截图套壳 + 图片切割合并）

日期：2026-12-22；版本：**2.6 / versionCode 26（不变）**

## 背景

延续用户「继续增加功能，直接移植源码，不要自己设计」要求，继续从 GitHub 上游 `T8RIN/ImageToolbox`（Apache-2.0）选取依赖可控、算法独立的两个模块落地，均保留原许可头、版权与来源说明，应用内只补主题一致的页面、路由、入口、SAF 保存与必要适配：
- `feature/screenshot-framing` 的 `ScreenshotFramingBitmapRenderer.kt` 与预设/比例模型，新增「截图套壳」工具。
- `feature/image-cutting` 的 `CutParams.kt` / `AndroidImageCutter.kt`，新增「图片切割合并」工具。

## 改动文件

- 新增 `app/src/main/java/com/t8rin/imagetoolbox/feature/screenshot_framing/presentation/components/ScreenshotFramingBitmapRenderer.kt`（与上游逐字节一致）
- 新增 `.../presentation/model/ScreenshotFramingParams.kt`、`FramingBackgroundPreset.kt`、`FramingAspectRatio.kt`（保留 Apache-2.0 头与预设颜色）
- 新增 `app/src/main/java/com/t8rin/imagetoolbox/image_cutting/domain/CutParams.kt`（与上游逐字节一致）
- 新增 `.../image_cutting/data/AndroidImageCutter.kt`（去 Hilt/ImageGetter，保留切分/合并算法与 Apache-2.0 头；名称解构改写为 `.first/.second` 适配 Kotlin 版本）
- 新增 `media/ScreenshotFrameScreen.kt`、`media/ImageCutScreen.kt`
- 修改 `ui/QfRoutes.kt`（`TOOL_SCREENSHOT_FRAME` / `TOOL_IMAGE_CUT`）、`ui/MainScreen.kt`（注册两个 composable）、`ui/screens/ToolsScreen.kt`（设计新增两个工具条目）
- 修改 `core/AppVersion.kt`（R71 置顶公告）、`README.md`、`THIRD_PARTY_NOTICES.md`（第三十二节）
- 新增 `CHANGELOG_v2.6_R71.md`、本报告；许可证沿用 R69 的 ImageToolbox-Apache-2.0 副本，无新增依赖

## 验证

- 编译：首次 `:app:compileReleaseKotlin` 失败（`/home/user/qf_r71_compile1.log`，3m22s，7 处名称解构需 Kotlin 2.5）；改写 `.first/.second` 后第二次编译成功（`qf_r71_compile2.log`，3m38s，仅有既有 Icons 弃用警告）。
- DEX：`:app:mergeDexRelease` 成功（`qf_r71_dex1.log`，6m13s）。
- 打包：`:app:assembleRelease -x lintVitalAnalyzeRelease -x lintVitalRelease` 成功（`qf_r71_release1.log`，3m41s，签名校验通过）。
- 版本与 SDK：aapt2 三包 `com.toolbox.allinone versionCode='26' versionName='2.6'`，minSdk 29 / targetSdk 35。
- 签名：apksigner 三包证书 SHA-256 `8252166e663f787f09aaa61a6319d19b42a533f4dd841b7e96d37dc0e1a6362d`。
- DEX 检索：三包均含 `ScreenshotFramingBitmapRendererKt`、`AndroidImageCutter`、`CutParams`、`ScreenshotFrameScreenKt`、`ImageCutScreenKt` 及「截图套壳」「图片切割合并」「渐变留白」「qingfeng-frame-」「qingfeng-cut-」；APK 含 ImageToolbox 与 CryptX 许可资源，zip 校验通过。
- 三包 SHA-256：arm64 `b898062f71f62386a4e08e8fa947a742216bb1cc3936103c50471fa2ddb65d97`（183,755,529B）、universal `5a56f5c29d271b3af48b8a8728f254a71c9c6b074735ea5372bac652dc2fff80`（245,919,185B）、x86_64 `9fb679f45713f02d46ce841ede95c574c0fd49dd3bc103238fb8c130df450813`（190,964,707B）。

## 未做与风险

- 无真机/模拟器：截图套壳实时预览流畅度、滑块高频渲染、完整分辨率导出耗时/内存与 PNG/JPG 保存，图片切割双向区间与保存尚未真机实测；未执行 JVM 单测与 layoutlib 截图（4GB 构建机限制）。
- 截图套壳实时预览最长边 1000px、≤130 万像素；保存时按上游默认 `maxBitmapPixels = 16,777,216f` 与可用内存自适应缩放。
- 图片切割合并去掉了 Hilt/ImageGetter 接线并补 `safeConfig`/空输出保护，核心算法与上游一致，但未与上游 APK 做输出图逐像素对比。
- 两项工具不覆盖原图，输出通过 SAF `CreateDocument` 由用户选择位置/文件名。
