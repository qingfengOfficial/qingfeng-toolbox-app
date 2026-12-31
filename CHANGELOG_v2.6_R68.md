# 清风工具箱 v2.6（R68 持续增强）更新公告记录

> 记录时间：2026-12-22（UTC+8）  
> 版本基线：**versionName 2.6 / versionCode 26（保持 2.6 不变）**  
> 主题：视频处理新增文字水印、图片水印与背景音乐

## 一、视频处理新增三项叠加能力

依据 `ROUND281_GITHUB_OPEN_SOURCE_PORT_20261213.md` 中 EpMedia / RxFFmpeg 的「LOGO、字幕、BGM」视频配方缺口；clean-room 自研，复用现有 `ffmpeg-kit-full`，无新增依赖。

- `media/videotools/VideoToolkitEngine.kt`：
  - `Operation` 新增 `TEXT`（文字水印）、`LOGO`（图片水印）、`BGM`（背景音乐）。
  - 新增 `OverlayPosition`（6 位置）、`TextSize`（3 档）、`TextColor`（白/黄/黑）、`LogoScale`（3 档）。
  - `Request` 新增 `text / textPosition / textSize / textColor / textBackground / logoFile / logoPosition / logoScale / logoOpacity / bgmFile / bgmVolume / bgmKeepOriginal`；输出名后缀 `text_overlay` / `logo_overlay` / `bgm`。
  - 新增 `prepareLogo`（复制到私有缓存 + 30 MB 上限 + `BitmapFactory` 边界校验）与 `prepareBgm`（复制 + 100 MB 上限 + `MediaMetadataRetriever` 时长校验），以及 `deleteAsset`。
  - 文字：按视频显示宽度（旋转 90/270 时交换宽高）计算字号，Canvas 绘制最多 3 行（按宽度逐字换行）、半透明圆角黑底、阴影，输出透明 PNG；FFmpeg `overlay` 叠加。
  - 图片水印：按显示宽度 × 比例算出目标宽度，`scale=<w>:-2,format=rgba,colorchannelmixer=aa=<opacity>` 后 `overlay`。
  - 背景音乐：`-stream_loop -1 -i` 循环；保留原声且视频有音轨时 `[1:a]volume,aresample[bgm];[0:a][bgm]amix=inputs=2:duration=first:dropout_transition=2[aout]`；否则只映射背景音乐；`-map 0:v:0 -c:v copy -c:a aac -b:a 128k -shortest`。
  - `buildOverlayCommand` 与 `overlayPosition` 暴露为 internal 便于单测；`processLegacy` 在合成后清理文字图层临时 PNG。
- `media/videotools/VideoToolkitScreen.kt`：
  - 新增文字水印面板（文本输入 120 字上限、位置/字号/颜色 chips、黑底开关）、图片水印面板（选图/更换/移除、位置/大小 chips、不透明度滑块）、背景音乐面板（选音乐/更换/移除、音量滑块、保留原声开关，无音轨时自动说明）。
  - logo 与 bgm 私有缓存文件在替换/移除/页面销毁时删除；开始按钮在未输入文字/未选图片/未选音乐时禁用。
  - `iconFor` 新增 TextFields / BrandingWatermark / MusicNote 图标。
- 工具中心 `视频处理` 条目说明与标签补「水印」「背景音乐」。
- 新增 `VideoOverlayTest`（6 项：文字命令、空文字校验、图片缩放/透明度/位置、旋转宽度、混音、无音轨/替换原声）。

## 二、公告与文档

- `core/AppVersion.kt` 新增置顶公告 `v2_6_enhance_video_overlay_bgm_2026_12_22`。
- `README.md` 更新为 R68；`THIRD_PARTY_NOTICES.md` 新增第二十九节。
- 新增本文件、`reports/ROUND297_R68_VIDEO_OVERLAY_20261222.md`。
- 版本号保持 2.6 / versionCode 26 未变。

## 三、验证与边界

- 编译、打包、三包校验见 ROUND297 报告。
- 无真机/模拟器：文字中文渲染、图片水印位置、背景音乐混音与循环截断均未真机实测；本轮未执行 JVM 单测（4GB 构建机限制）。
- 文字水印/图片水印会重编码视频（mpeg4 q4），背景音乐不重编码画面；未提供多图层同时叠加（每次选择一种操作）。
