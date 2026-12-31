# 清风工具箱 v2.6 · R72 变更记录（2026-12-23）

> 版本号仍为 **2.6 / versionCode 26**，不递增。本轮覆盖用户选择的四个方向：继续直移 ImageToolbox 轻量模块、强化 R71 与已有工具体验、按高星开源清单补新工具、UI 动效与主题打磨。

## 新增工具

### 1. 图片对比（工具中心 → 设计）
- 逐字节复制 `T8RIN/ImageToolbox`（Apache-2.0）`feature/compare` 的 `CompareAnimationParams.kt` 与 `CompareAnimationRenderer.kt`。
- 支持分别选择原图 / 对比图（800 万像素上限）并一键交换；预览缩到最长边 ≤1600px；画布最长边 1080px。
- 手动对比：在预览图上直接拖动分界线，或用滑块精确调整 0–100%；支持左右擦除 / 上下擦除。
- 自动 A/B 动画：由上游 `CompareAnimationParams.positionAt()` 驱动（3/4/6/8 秒一个周期，缓入缓出），按 Compose 帧时钟读取位置；关闭应用动效时不创建动画并提示。
- 标签：原图右下角、对比图左上角显示可编辑标签（≤12 字），可开关；深色半透明底 + 白字，由上游渲染器绘制。
- 导出：按 `CompareAnimationParams.outputSize()` 计算 1080/2048/4096 最长边，用上游渲染器按当前分界位置渲染完整分辨率对比帧，SAF 另存 PNG 或 JPG 95%，命名 `qingfeng-compare-yyyyMMdd-HHmmss.png/.jpg`。
- 未移植：上游依赖 t8rin GifEncoder 的 `CompareAnimationEncoder.writeGif()`（不导出 GIF）。

### 2. 音频封面提取（工具中心 → 媒体）
- `AudioCoverResult.kt` 逐字节复制自 `T8RIN/ImageToolbox`（Apache-2.0）`feature/audio-cover-extractor`；`AndroidAudioCoverRetriever.kt` 保留 `MediaMetadataRetriever -> embeddedPicture ?: frameAtTime` 取图流程，去掉 Hilt/ImageGetter/ImageCompressor/ShareProvider，改为解码后写 `cacheDir/qf_audio_cover_*.png` 并返回原样 `AudioCoverResult.Success(路径)`。
- SAF 选择音频，读取内嵌封面并显示尺寸；另存无损 PNG（`qingfeng-cover-<歌名>-yyyyMMdd-HHmmss.png`）。
- 临时缓存文件在切换音频或离开页面时自动删除；无内嵌封面时给出明确提示。

### 3. EXIF 隐私清理（工具中心 → 安全）
- 基于工程已有依赖 AndroidX ExifInterface 1.4.2（Apache-2.0，无新增依赖）。
- 选图后列出品牌、型号、镜头、序列号、软件、作者、版权、方向、拍摄/数字化/修改时间、时区、光圈、快门、ISO、焦距、等效焦距、曝光补偿、白平衡、闪光灯、测光模式与 GPS 坐标/海拔/时间/方向；GPS 与设备字段标红并显示醒目提示。
- **仅清除 GPS 与设备信息**：将原文件流复制到 cacheDir 临时文件，用 `ExifInterface` 逐项 `setAttribute(tag, null)` 后 `saveAttributes()`，再流复制到用户选择的位置；保留原始压缩数据与其余 EXIF。非 JPEG 等不支持保存属性的格式会提示改用全部清除。
- **全部清除并重新编码**：`ImageStegoEngine.loadBitmap` 解码（800 万像素上限，自动按 EXIF 方向摆正）后输出 PNG 或 JPG 95%，不携带原 EXIF/XMP/IPTC 元数据。
- 原图只读不覆盖；SAF 另存 `qingfeng-exif-clean-yyyyMMdd-HHmmss.<ext>`。

## 强化 R71 新工具

- `ScreenshotFrameScreen` 与 `ImageCutScreen`：SAF 选择位置后的 PNG/JPEG 编码与写入移到 `Dispatchers.IO`，并复用 `busy` 状态在按钮与状态行显示「正在编码并写入图片…」，避免大图压缩阻塞主线程。
- 两页各新增「恢复默认」：截图套壳恢复 Aurora 渐变、自由比例、留白 12、圆角 4、阴影开（模糊 4 / 不透明度 30%）、PNG；图片切割恢复 0–100% 区间、关闭反选、PNG。
- `ImageCutScreen` 来源说明补充 Kotlin 名称解构适配说明。

## UI 动效与主题打磨

- `ToolboxTheme`：新增 `animateQfColorScheme`，强调色 / 深浅 / 主题套装切换时对 primary/onPrimary/primaryContainer/onPrimaryContainer/secondary/onSecondary/secondaryContainer/onSecondaryContainer/tertiary/onTertiary/background/onBackground/surface/onSurface/surfaceVariant/onSurfaceVariant/outline/outlineVariant/error/onError 共 20 个角色做 280ms（随动效缩放 120–420ms）颜色过渡；关闭应用动效或系统动画时直接返回目标色板，不创建动画。
- 音乐歌词页：当前歌词行的放大与透明度过渡改为 `spring(0.82, 380)` 弹簧 + 按动效缩放 180ms 的透明度过渡；`LocalMotionEnabled=false` 时使用 `snap()`，不创建动画。
- 此前已有的逐字歌词 `KaraokeWipeText`（单次排版 + 绘制阶段 clipRect 读取逐帧时钟）保持不变。

## 接线与文档

- `QfRoutes` 新增 `TOOL_IMAGE_COMPARE` / `TOOL_AUDIO_COVER` / `TOOL_EXIF_CLEAN`，`MainScreen` 注册三个全屏 composable，`ToolsScreen` 工具数由 76 增至 79（设计/媒体/安全各 1）。
- `AppVersion` 新增置顶公告 `v2_6_upstream_port_compare_audio_cover_exif_2026_12_23`；README、THIRD_PARTY_NOTICES 第三十三节同步更新；未新增 Gradle 依赖与许可证副本。

## 未做与局限

- 无真机/模拟器实测：图片对比拖动与动画流畅度、导出、GIF 未移植、音频封面在不同容器格式上的兼容性、EXIF 部分清除在 PNG/WebP/JPG 上的实际行为、主题颜色过渡与歌词弹簧观感均待真机验证。
- 未执行 JVM 单测、Debug 全量编译与 layoutlib 截图（4GB 构建机限制）。
