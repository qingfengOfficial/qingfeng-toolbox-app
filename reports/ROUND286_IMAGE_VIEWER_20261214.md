# Round286：图片查看器重构——全屏、缩放、翻页、存相册

日期：2026-12-14
状态：源码完成；静态审计 76/76、`ImageViewerLogicTest` 10/10、`:app:compileDebugKotlin` 与 `:app:assembleDebug` 通过；三个 APK 均为 98 / 2.8；尚未真机验收。

## 一、原缺陷 → 修复对照

Round285 结束时，图片分支只有一句 `AsyncImage(model, contentScale = Fit)`，下面 12 条都是由此派生的问题，本轮逐条修完。

| # | 原缺陷 | 本轮修复 | 落点 |
|---|---|---|---|
| 1 | 不能缩放、不能平移 | 双指缩放、拖动平移、双击放大、边界回弹 | `ImageViewerScreen` + `zoomable:1.6.1` |
| 2 | 不能全屏（`fullscreenPreferred` 全工程无消费点） | 独立全屏页，黑底，单击隐藏工具栏 | `ImageViewerRoute` / `image_viewer/{payload}` |
| 3 | 无加载态、无失败态，坏图一片空白 | 加载进度；失败显示「无法解码」+ 系统打开入口 | `SubcomposeAsyncImage` loading/error |
| 4 | SVG 归图片却无解码器 | 接 `coil-svg` 的 `SvgDecoder` | `AppImageLoader` |
| 5 | 不能看同目录上一张/下一张 | 内存清单 + 底部缩略条 + 两侧箭头，越界循环 | `ImageGalleryStore` |
| 6 | 文件浏览所有图片同一泛型图标 | 改为真实缩略图（网格/列表都换） | `BrowserThumb` |
| 7 | `ParseResult.Image` 的尺寸无任何消费点 | 顶栏「3 / 12 · 1080×2400」，信息弹窗补尺寸、比例、MP、形态 | `FilePreviewScreen` 信息弹窗 |
| 8 | 透明底图片在浅色背景上看不清 | 看图页加棋盘格底 | `ImageViewerScreen` |
| 9 | 动图（GIF / 动态 WebP）只出第一帧 | 接 `coil-gif` 的 `ImageDecoderDecoder` | `AppImageLoader` |
| 10 | 不能存到相册 | 写 `Pictures/清风工具箱`，重名 `-1`、`-2`，不覆盖 | `ImageSaveSupport` |
| 11 | 不能旋转 | 每次 90°，只影响显示，不改原文件 | `ImageViewerScreen` |
| 12 | 长图、全景被压成一条线 | 长图（高/宽 ≥ 3）与全景（宽/高 ≥ 3）判定，信息弹窗明确标注，看图页按原始比例适配 | `ImageMeta` |

## 二、实现

新增 `com.toolbox.allinone.imageviewer` 包，六个文件：

- `ImageMeta.kt`：纯 JVM 逻辑——最简比例（极端比例退回小数）、长图/全景、MP、格式集合（jpg/jpeg/png/webp/gif/bmp/heic/heif/avif/svg）、文件名清洗、重名编号、翻页取模、MIME 推断。
- `ImageGalleryStore.kt`：同目录图片内存清单，上限 200 项，只在打开图片时写入，不做磁盘索引。
- `ImageSaveSupport.kt`：`MediaStore` 写入，`RELATIVE_PATH = Pictures/清风工具箱`，`IS_PENDING` 1→0，失败删除半成品，最多试 4 个名字。
- `AppImageLoader.kt`：单例 `ImageLoader`，在默认组件上追加 `SvgDecoder` 与 `ImageDecoderDecoder`；`ImageProbe` 用 `inJustDecodeBounds` 只读文件头拿宽高，配合 `OpenableColumns.SIZE` 拿字节数，不分配整张位图。
- `ImageViewerRoute.kt`：`image_viewer/{payload}`，payload 是 Base64 URL-safe 编码的 uri，避免路径分隔符进路由。
- `ImageViewerScreen.kt`：全屏页本体——黑底、单击显隐工具栏、缩放平移、缩略条、箭头、旋转、存相册、分享、系统打开、信息弹窗、错误面板，以及跳图片工具箱的入口。

改造三处：

- `FilePreviewScreen`：图片分支从静止 `AsyncImage` 换成 300dp 黑底缩略卡 + 全屏按钮 + 失败面板；`ViewerBody` 增加 `onOpenImage`；信息弹窗新增 `ParseResult.Image` 分支，显示尺寸、比例、MP 与长图/全景标记。
- `FileBrowserScreen`：新增 `BrowserThumb`，网格与列表的图片条目都换成真实缩略图；`openEntry` 之前把同目录图片写进 `ImageGalleryStore`，翻页才有数据。
- `MainScreen`：注册看图路由（放在 `READER_HUB` 之前）。

依赖与版本：`io.coil-kt:coil-svg:2.7.0`、`io.coil-kt:coil-gif:2.7.0`、`net.engawapg.lib:zoomable:1.6.1`，均为 Apache-2.0；`versionCode 98` / `versionName 2.8`，`AppVersion` 同步，公告新增「v2.8 全屏看图器」。

## 三、验证

| 项 | 命令 | 结果 |
|---|---|---|
| 静态审计 | `python3 tools/audit_image_viewer.py` | 76/76 passed |
| 单测 | `:app:testDebugUnitTest --tests ImageViewerLogicTest` | 10/10 |
| 编译 | `:app:compileDebugKotlin` | BUILD SUCCESSFUL |
| 打包 | `:app:assembleDebug --offline` | BUILD SUCCESSFUL |
| 版本核对 | `aapt2 dump badging` × 3 | 均 `versionCode='98' versionName='2.8'` |

产物：`app-arm64-v8a-debug.apk` 201MB、`app-universal-debug.apk` 260MB、`app-x86_64-debug.apk` 208MB。

编译期踩到的三个坑（已修）：

1. `AppVersion` 插入公告常量时把 2.7 的函数体截断，留下一串孤立字符串表达式——补回 `ANNOUNCEMENT_BODY_2026_12_13_V27` 声明。
2. Coil 2.7 的 `SvgDecoder` 在 `coil.decode` 包而不是 `coil.svg`；`ImageDecoderDecoder` 不在 `coil-base`，在 `coil-gif`——改导入并补依赖。
3. `facts` 是 `by mutableStateOf` 委托属性，`if (facts != null)` 不能 smart cast——先取局部 `val shownFacts = facts`。

单测同时抓到一个真 bug：`sanitizeName("")` 会回落成「图片」，导致无扩展名文件被存成 `名字.图片`；已把扩展名清洗改成 `fallback = ""`。

## 四、没做 / 边界

- HDR、广色域、色彩配置转换：仍交给系统解码，不做手动 tone mapping。
- 图片编辑（裁剪、滤镜、EXIF 写入）：仍在图片工具箱，不在看图页。
- 网络图片：看图页只吃 `content://` / `file://`，不加载 http。
- 超大图 subsampling：只用 Coil 默认采样（长边上限 8192），没有引入 `subsampling-scale-image-view`。
- 左右滑屏翻页：用箭头 + 缩略条替代，避免横向拖拽和缩放手势打架；`HorizontalPager` 留作后续。
- 动图暂停/逐帧：只保证能播，不做帧控。
- 真机验收：环境无 ADB 设备、无模拟器、SDK 无 system-images、无 `/dev/kvm`，只能做到编译级与 JVM 级验证。

## 五、风险

- 手势与父级滚动容器的冲突只在 Compose 预览与代码层核对过，真机上需要确认看图页边缘拖拽不回弹到列表。
- 同目录清单是内存态，进程被杀后首次进入只有单图；不落盘是刻意取舍，避免维护索引缓存。
- `MediaStore` 在 Android 10 以下的兼容路径未实测（minSdk 29，理论上不触发）。
