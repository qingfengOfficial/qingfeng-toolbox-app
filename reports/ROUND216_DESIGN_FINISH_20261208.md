# R216 设计收口（v2.9.34 / versionCode 87）

日期：2026-12-08
承接 R215 设计审查。按用户要求继续只改源码、未编译。opencode 只读评审参与复查。

## 一、本轮完成
### 1. 播放器画中画（PiP）
- `AndroidManifest.xml` 的 `.MainActivity` 增加 `android:supportsPictureInPicture="true"`，沿用 R210 已有的 `orientation|screenSize|smallestScreenSize|screenLayout` configChanges，进入 PiP 不重建播放器。
- `OnlineCinemaPlayerScreen` 增加 PiP 按钮：运行时检测 `FEATURE_PICTURE_IN_PICTURE`，调用 `enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)))`；API 26 以下不显示入口。
- 与全屏、投屏、睡眠定时、长按 2x 共用同一播放器实例，PiP 返回后继续当前进度。

### 2. 空态统一
- 删除在线影视自建的 `CinemaEmptyState`，四处改用全局 `ui/theme/QfProductUi.kt` 的 `QfEmptyPanel`：片库无结果、直播无源、收藏影片、收藏频道。
- 文件浏览“空目录/无匹配文件”改用 `QfEmptyState`，并补充“新建/发送”“清空筛选”的可执行提示。
- 文件分享“还没有传输记录”改用 `QfEmptyState`，说明保留最近 50 条。
- 现有全局空态组件：`QfEmptyState`（卡片+圆形图标，适合页面级）、`QfEmptyPanel`（轻卡片，适合列表内）。后续不再新增页面私有的 Empty 组件。

### 3. 触控反馈
- 在线影视海报卡从裸 `.clickable` 改 `qfClickable`，恢复 0.975 按压缩放。
- 文件分享历史行从裸 `.clickable` 改 `qfClickable`。
- R215 已放大的 48/44dp 触控区保持。

### 4. 审查指标变化
- 小于 44dp 的 `IconButton`：31 → 21 处。
- 裸 `.clickable`：44 → 42 处。
- 页面私有 Empty 组件：本轮删除 1 个（`CinemaEmptyState`），在线影视/文件域不再各写一套。

## 二、仍待办（如实记录）
- 还有 21 处小触控按钮，集中在文件浏览器双栏工具栏等密集布局，需要按栏宽单独设计，不能统一放大。
- 42 处裸 `.clickable` 里有一部分是列表整行点击，统一换 `qfClickable` 会带来过多缩放，需按场景区分。
- 66 个文件仍含手写空态文案，下一步按模块（音乐/阅读/设置）逐域替换。
- 749 处字面量颜色尚未收口到主题 token。

## 三、风险
- 未编译，PiP 的 Manifest 声明与 `enterPictureInPictureMode` 仅通过静态检查/opencode 复查，需真机验证分屏、返回与后台行为。
- `QfEmptyPanel` 在 LazyColumn item 内自带 Surface，视觉上比原自定义空态更“卡片化”，需真机看密度。
