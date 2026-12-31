# Round297 · 清风工具箱 v2.6 R68：视频文字/图片水印与背景音乐

日期：2026-12-22；版本：**2.6 / versionCode 26（不变）**

## 背景

延续 `reports/ROUND281_GITHUB_OPEN_SOURCE_PORT_20261213.md`：EpMedia / RxFFmpeg 的 LOGO、字幕、BGM 视频配方仍缺；R59 只有提亮/对比度/降噪/倒放等滤镜。本轮在现有视频处理页补齐三项叠加能力，复用现有 ffmpeg-kit，无新增依赖。

## 改动文件

- 修改 `media/videotools/VideoToolkitEngine.kt`、`media/videotools/VideoToolkitScreen.kt`
- 修改 `ui/screens/ToolsScreen.kt`（视频处理说明/标签）
- 修改 `core/AppVersion.kt`、`README.md`、`THIRD_PARTY_NOTICES.md`
- 新增 `app/src/test/java/com/toolbox/allinone/media/VideoOverlayTest.kt`
- 新增 `CHANGELOG_v2.6_R68.md`、本报告

## 验证

- 编译：第 1 次因 Python 替换吃掉 Kotlin 字符串中的 `\"` 转义导致语法错误；用 raw 字符串修复后第 2 次 `compileReleaseKotlin` BUILD SUCCESSFUL in 3m 11s。
- 打包：`mergeDexRelease` BUILD SUCCESSFUL in 4m 22s；`assembleRelease -x lintVital*` BUILD SUCCESSFUL in 3m 20s（签名校验 OK）。
- 三包：aapt2 `versionCode=26 versionName=2.6` minSdk 29；apksigner 证书 SHA-256 `8252166e...a6362d` 与 R67 一致。
- 三包 DEX 均含「文字水印」「图片水印」「背景音乐」「保留原声（混音）」「colorchannelmixer=aa=」「amix=inputs=2:duration=first」「-stream_loop -1」与 `BrandingWatermark`。
- 产物 SHA-256：
  - arm64-v8a `7d6a1f59f6f7d96de0beb44a96f09aab3fee4454aaf277e632bc64376ab31d4f`
  - universal `e4a8d11d5a3499da67858676160d7370742985d8fcb657849e2b3af33c471377`
  - x86_64 `cef73ae51b1d67d89676f2d20a055bf5479eec921e20cc0ef6b10cf4fbdfba6f`
- 单测 `VideoOverlayTest`（6 项）已写入但本轮未执行（4GB 构建机限制）。
- 静态契约：视频 15 种操作（新增 TEXT / LOGO / BGM）；水印位置 6 种、字号 3 档、颜色 3 种、Logo 3 档大小、透明度 20%–100%、BGM 音量 5%–100%、混音/替换原声两种模式。

## 未做与风险

- 无真机：中文文字图层渲染（字体/换行/emoji 取决于系统字体）、PNG 透明底 LOGO、BGM 循环与 `-shortest` 截断、旋转视频水印位置未实测；未执行 JVM 单测。
- 每次只支持一种操作（文字水印 / 图片水印 / 背景音乐），不支持三者同时叠加；水印会重编码画面（mpeg4 q4）。
- 未新增第三方依赖。
