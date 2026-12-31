# R142 当前全部界面截图重渲染（2026-12-27）

## 一、目的

用当前 R142 源码重新离线渲染全部 Compose `@Preview` 界面截图，与渲染前保存的基线哈希（`backups/r142-ui-shots/before.sha256`，127 张参考图）逐张对比，找出 R125 主题重做后至 R130–R140 组件库迁移、R142 修复期间真正发生视觉变化的界面，交付当前全部界面图册与变化截图。

## 二、做法

- 环境：JDK 21（`/home/user/android-build/jdk21`）+ `:app:updateDebugScreenshotTest --offline --no-daemon`，`-Xmx2560m -XX:MaxMetaspaceSize=512m -XX:ReservedCodeCacheSize=128m`，单次全量渲染 13 个截图测试类、134 个 `@PreviewTest` 预览。
- 编译：`compileDebugScreenshotTestKotlin` 已在渲染前完成（`build_r142_shots_compile3.log`，`BUILD SUCCESSFUL in 9m 33s`）；最后一轮全量渲染日志 `build_r142_shots_all2.log`。
- 渲染结果：`updateDebugScreenshotTest` 处理全部 134 个预览；由于 11 个预览触发 layoutlib `ScreenshotRenderException`，任务最终以 `BUILD FAILED in 6m 8s` 结束；**成功的预览图均已写回 `src/app/src/screenshotTestDebug/reference/`**，失败项按下表保留旧图或无图，不伪造新图。
- 对比方法：渲染前先把 127 张参考图的 SHA-256 写入 `backups/r142-ui-shots/before.sha256`；渲染后重新计算每张 PNG 的 SHA-256，与基线逐张对比；同时解析渲染日志的 FAILED 记录区分「渲染失败」与「一致的旧图」。
- 生成脚本：`src/tools/build_ui_gallery_r142.py`（读取参考 PNG、基线哈希与失败日志，生成图册、索引、差异清单与变化截图压缩包）。

## 三、结果统计

| 项目 | 数量 | 说明 |
|---|---:|---|
| `@PreviewTest` 预览函数 | 134 | 13 个截图测试类 |
| 当前参考 PNG | 127 | 与渲染前数量一致，未丢失旧图 |
| 本轮变化（哈希不同） | **73** | 本轮新渲染，已列入 `change-list.tsv` 的 `changed` |
| 与基线一致（哈希相同） | 53 | 本轮未发生像素变化 |
| 本次渲染失败·沿用旧图 | 1 | 权限中心（PermissionCenter），保留基线旧图 |
| 本次渲染失败·无图 | 10 | layoutlib 环境限制，无新图 |
| 基线即无参考图 | 1 | R64Showcase `R64MusicHistoryScreenshot` |
| 无参考图预览合计 | 11 | 10 项本次失败 + 1 项基线即无图 |

### 变化分布（73 张）

| 截图测试类 | 变化数 | 代表界面 |
|---|---:|---|
| FeatureTourPart2 | 37 | 工具索引、工具管理、主题工作室、全局搜索、API 调试器、图片工具箱、PDF 工具箱、Excel 转 PDF、天气数据卡、快传/局域网传输、阅读中心、通知中心、桌面小组件、工作台等 |
| FeatureTour | 24 | 8 个工具合集页（时间与专注、传感器与检测、密码与验证、颜色与图标、设备与应用、网络与接口、文档与图像、阅读中心）、全部工具、时钟、倒数日、番茄钟、八字、加密与哈希、颜色工具、单位换算、日期计算、垃圾分类、图标库、备忘录、密码生成、二维码、随机工具、设置 |
| GoogleTheme | 6 | Google 首页/完整首页、iOS 首页/深色首页/最近空态/iOS 控件画廊 |
| FileShareShowcase | 3 | 清风快传发送页/接收页/传输记录 |
| GlassTheme | 2 | 液态玻璃完整首页/深色首页 |
| CinemaShowcase | 1 | 清风影厅直播 |

> 说明：基线为 R125 主题重做后的 127 张参考图，本轮变化主要来自 R130–R140 的 mochi-compose 组件库迁移/页面头部与卡片统一、合集页分类入口改版、设置/主题页重排等；R142 本身修的是启动与路由逻辑，不改变视觉设计。

### 渲染失败明细（11 项，均保留旧图或无图，不冒充新图）

| 测试类 | 预览函数 | 界面 | 结果 |
|---|---|---|---|
| FeatureTourPart2 | MusicHomeScreenshot | 音乐首页 | 无图（layoutlib 失败） |
| FeatureTourPart2 | MusicRankingsTourScreenshot | 音乐排行榜页 | 无图 |
| FeatureTourPart2 | MusicPlaylistScreenshot | 歌单推荐 | 无图 |
| FeatureTourPart2 | VideoCenterScreenshot | 视频中心 | 无图 |
| FeatureTourPart2 | FileBrowserScreenshot | 文件浏览 | 无图 |
| FeatureTourPart2 | FlashScreenshot | 手电筒 | 无图 |
| FeatureTourPart2 | MagnifierScreenshot | 放大镜 | 无图 |
| FeatureTourPart2 | InfraredScreenshot | 红外遥控 | 无图 |
| FeatureTourPart2 | DiagnosticTourScreenshot | 诊断 | 无图 |
| FeatureTourPart2 | FileCleanerScreenshot | 垃圾清理 | 无图 |
| FeatureTourPart2 | PermissionCenterScreenshot | 权限中心 | 失败，沿用基线旧图 |
| R64Showcase | R64MusicHistoryScreenshot | R64 最近播放筛选 | 基线即无图 |

## 四、产物

- `界面设计图-v2.6-R142/index.html`：单文件界面图册（4.1 MB，内嵌缩略图，支持「只看本轮变化 73」「与基线一致 53」「渲染失败·沿用旧图 1」筛选与搜索；点击可在 `assets/` 打开 720px WebP）。
- `界面设计图-v2.6-R142/assets/`：127 张当前参考图的 720px WebP 版本。
- `界面设计图-v2.6-R142/索引.txt`：变化 73 / 一致 53 / 渲染失败 11 的完整清单与文件路径。
- `界面设计图-v2.6-R142-变化截图.zip`：73 张**变化界面**的原始 PNG（按 `01_`～`73_` 连续命名，16 MB）。
- `backups/r142-ui-shots/change-list.tsv`：逐预览差异清单（`changed` / `same` / `failed_kept` / `failed_no_image`，含新旧 SHA-256）。
- `src/tools/build_ui_gallery_r142.py`：图册与差异清单生成脚本，可复现。

## 五、验收

1. `src/app/src/screenshotTestDebug/reference` 下当前 PNG 数量 = 127（≥120），全部有效（Pillow 可读，宽度 1024）。
2. `界面设计图-v2.6-R142/索引.txt`、`index.html`、`backups/r142-ui-shots/change-list.tsv` 均非空。
3. 差异清单区分 `changed`（73）、`same`（53）、`failed_kept`（1）、`failed_no_image`（11），不把旧图当新图。
4. 人工查看变化截图：合集页改为新版分类/分组卡片入口，设置页与主题工作室为新的分组列表/主题卡样式，工具页统一新头部与卡片语言，iOS/液态玻璃/Google 首页与控件画廊按新主题规范呈现。

## 六、边界与未做

- 本结果来自 layoutlib 离线渲染的 Compose `@Preview`，**不是真机截图**；系统状态栏、真实权限弹窗、相机、ExoPlayer 播放画面等未在预览中运行。
- 未修改任何业务源码、主题定义、路由、依赖、APK 与版本号。
- 音乐首页/排行榜/歌单推荐、视频中心、文件浏览、手电筒、放大镜、红外、诊断、垃圾清理等 10 个预览因 layoutlib 限制此次无图；权限中心沿用旧图，需在真机复核。