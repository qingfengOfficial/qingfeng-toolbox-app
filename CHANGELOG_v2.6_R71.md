# 清风工具箱 v2.6（R71 持续增强）更新公告记录

> 记录时间：2026-12-22（UTC+8）  
> 版本基线：**versionName 2.6 / versionCode 26（保持 2.6 不变）**  
> 主题：继续按用户要求直接移植上游源码——ImageToolbox 截图套壳与图片切割合并

## 一、截图套壳（直接移植 ImageToolbox）

- 上游：`T8RIN/ImageToolbox`（Apache-2.0，Copyright (c) 2026 T8RIN (Malik Mukhametzyanov)），`feature/screenshot-framing` 与 `core/ui` / `core/domain` 相关模型。
- **原样复制** `ScreenshotFramingBitmapRenderer.kt` 到 `app/src/main/java/com/t8rin/imagetoolbox/feature/screenshot_framing/presentation/components/`，与上游逐字节一致，保留 Apache-2.0 头。渲染函数的背景渐变、圆角 BitmapShader、阴影反选裁剪、画布比例扩展、`maxBitmapPixels` 与可用内存自适应缩放均未改写。
- 移植 `FramingBackgroundPreset.kt`：30 套渐变预设颜色与枚举名逐项来自上游 `GradientBackgroundPreset`，仅把 `@StringRes title` 改为中文 `title` 字段；`FramingAspectRatio.kt` 移植 `DomainAspectRatio` 的 `Free / Original / Custom / Numeric` 与 `value = width / height` 语义；`ScreenshotFramingParams.kt` 保留上游字段名和默认值（`padding=12`、`cornerRadius=4`、`showShadow=true`、`shadowBlur=4`、`shadowOpacity=30` 等），去掉未使用的 `outputFormat`。
- 新增 `media/ScreenshotFrameScreen.kt`：
  - 选图复用 `ImageStegoEngine.loadBitmap`（最多 800 万像素），预览最长边 ≤1000px、结果像素 ≤130 万以保持滑块流畅；保存时按原图完整分辨率重新渲染（上游默认 `maxBitmapPixels = 16,777,216f`，会按可用内存自动降采样）。
  - 30 套渐变预设 + 自定义双色 `#RRGGBB` / `#AARRGGBB`（自定义非法时禁用保存并提示）；渐变/纯色切换。
  - 画布比例：自由、原图、1:1、4:3、3:4、16:9、9:16、2:3、3:2、9:19.5（完全复用上游 `aspectRatio.value` 逻辑）。
  - 留白 0–30、圆角 0–20、阴影开关、阴影模糊 0–20、阴影不透明度 0–80%。
  - 输出 PNG 无损或 JPG 95%，`CreateDocument` 保存为 `qingfeng-frame-yyyyMMdd-HHmmss.png/.jpg`。
- 路由 `QfRoutes.TOOL_SCREENSHOT_FRAME = "tool_screenshot_frame"`；工具中心「设计」新增「截图套壳」。
- 许可证沿用 R69 的 `licenses/ImageToolbox-Apache-2.0.txt` 与 `app/src/main/assets/licenses/IMAGETOOLBOX_APACHE-2.0.txt`。

## 二、图片切割合并（直接移植 ImageToolbox）

- 上游：同上，`feature/image-cutting` 模块。
- **原样复制** `CutParams.kt` 到 `app/src/main/java/com/t8rin/imagetoolbox/image_cutting/domain/`，与上游逐字节一致。
- 移植 `AndroidImageCutter.kt` 为 `com.t8rin.imagetoolbox.image_cutting.data.AndroidImageCutter`：保留 `cutAndMerge()`、`toCutBounds()`、`cutRanges()` 与双层 `drawBitmap` 重组循环；去掉 Hilt/ImageGetter/调度器接线，改为 `object` 直接接收 `Bitmap`；`safeConfig` 替换为非 HARDWARE 位图配置回退（`HARDWARE`/空配置回退 `ARGB_8888`）；上游使用的 Kotlin 2.5 名称解构（`val [a, b] = pair`）改写为 `.first/.second` 以适配本工程 Kotlin 语言版本；并补 `outputWidth/outputHeight <= 0` 的防御性返回。
- 新增 `media/ImageCutScreen.kt`：
  - 选图复用 `ImageStegoEngine.loadBitmap`；预览最长边 ≤1100px，保存按原图完整分辨率重新计算。
  - 垂直（左右）与水平（上下）两方向起止滑块（0–100%，强制至少 2% 间距）；`PivotPair(0,1)` 时不切该方向（上游逻辑）。
  - 每个方向可切换「去除中间并拼接」（默认，`inverse=false`）或「反选：仅保留所选条带」（`inverse=true`）。
  - 快捷区间：去掉/只留中间竖条 1/3、去掉/只留中间横条 1/3、重置；双方向同时设置时按上游行列交叉重组。
  - 输出 PNG 无损或 JPG 95%，保存为 `qingfeng-cut-yyyyMMdd-HHmmss.png/.jpg`；仅回收本次新生成的中间位图，不回收/不覆盖原图。
- 路由 `QfRoutes.TOOL_IMAGE_CUT = "tool_image_cut"`；工具中心「设计」新增「图片切割合并」。

## 三、公告与文档

- `core/AppVersion.kt` 新增置顶公告 `v2_6_upstream_port_screenshot_frame_image_cut_2026_12_22`。
- `README.md` 更新为 R71；`THIRD_PARTY_NOTICES.md` 新增第三十二节，记录上游文件与适配点。
- 新增本文件与 `reports/ROUND300_R71_UPSTREAM_PORT_20261222.md`。
- 版本号保持 2.6 / versionCode 26 未变；未新增 Gradle 依赖。

## 四、验证与边界

- Release 编译、三 ABI 打包、签名与 DEX 校验见 ROUND300 报告。
- 无真机/模拟器：实时预览流畅度、滑块拖动连续渲染、完整分辨率导出耗时/内存、自定义颜色与 PNG/JPG 保存尚未真机实测；本轮未执行 JVM 单测（4GB 构建机限制）。
- 截图套壳实时预览每次滑块变化都会重绘（最长边 1000px、≤130 万像素）；保存时完整分辨率最高按上游规则 16,777,216 像素或可用内存 30% 自适应限制。
- 图片切割合并两方向同时反选等组合结果按上游交叉重组，页面文案已注明；极端区间导致输出为空时回退为原图（不应触发，因滑块强制最小间距与方向语义）。