# 清风工具箱 v2.2 — Round78 流畅度专项优化报告

日期：2026-11-04  
基线：Round77「整理合并报告版」  
本轮目标：优先降低音乐列表滚动时的重复网络/解码/内存开销，并减少文件列表滚动的无效布局动画。

## 一、实际修改

### 1. 音乐封面加载链路

修改 `app/src/main/java/com/toolbox/allinone/media/SongCoverImage.kt`：

- 为同一封面 URL 建立进程内请求合并表。并发列表项共享一个磁盘读取/网络下载/图片解码任务，避免同一封面被重复处理。
- 同时设置全局最多 3 个封面网络下载并发；网络连接超时和读取超时均为 5 秒。
- 下载响应必须为 2xx；下载体限制为 5 MiB，服务端未提供 Content-Length 时仍按读取过程限额。
- 先读取图片边界信息，再检查像素预算并按 256px 目标降采样，避免直接解码超大原图。
- 内存缓存保留 LRU 行为，最多 96 项，并增加 24 MiB 的位图内存预算，超额时从最近最少使用项开始淘汰。
- 磁盘缓存文件名改为 URL 的 SHA-256 前 128 bit，避免 `String.hashCode()` 碰撞让不同 URL 误用同一个封面文件。
- 磁盘缓存先写临时文件，完成压缩后再替换正式文件；修正旧逻辑可能短暂留下 301 个缓存文件的问题，最终限制为 300 个 `.img` 文件。
- Compose 封面加载统一经过同一条 IO 加载入口，删除原先“先读一次磁盘缓存，未命中后又在 fetchCover 里读一次”的重复路径。
- 小尺寸列表封面使用静态占位；仅 96dp 及以上的大封面保留 shimmer，避免列表几十张封面同时各自维持无限动画。

### 2. 列表滚动与布局

- `FileBrowserScreen.kt`：文件/文件夹行和网格卡片尺寸固定，移除无尺寸变化必要的 `animateContentSize()`；保留选择颜色反馈。列表和网格按文件/目录声明 `contentType`，继续使用 URI 稳定 key。
- `WidgetCenterScreen.kt`：小组件分类芯片和组件选项行补充稳定 key 与 contentType。
- `MusicLibraryScreen.kt`、`MusicHistoryScreen.kt`：为歌曲行声明固定 contentType，配合既有稳定 key 优化 Lazy 列表复用。

本轮没有调整音乐、阅读、视频三套独立主题，也没有重做视觉系统或取消页面必要的转场动画。

## 二、回归验证

| 检查项 | 结果 |
|---|---:|
| Round78 流畅度专项静态断言 | 15/15 通过 |
| 离线质量门禁 | 通过：XML 151/151；Kotlin 383 个；导航目的地 78 个、重复 0；资源引用 157 个、未解析 0；错误 0、警告 0 |
| 源码安全回归 | 17/17 通过 |
| Round60–70 既有定向回归 | 全部通过（覆盖文件/转换/二维码/小组件/阅读/视频/天气等） |
| Round71–77 音乐与音源回归 | 全部通过（Round71 18/18、72 13/13、73 32/32、74 27/27、75 9/9、76 15/15 + Kotlin domain assertions 14/14、77 26/26） |
| 播放/天气/闹钟回归 | 31/31 通过 |
| 阅读/视频动效回归 | 12/12 通过 |
| 阅读/视频 UI 专项 | 11/11 通过 |
| 视频播放器布局 | 12/12 通过 |

上述均为离线脚本与源码断言。它们证明目标代码结构和既有功能约束仍满足检查，不代表实际设备上的帧率、耗电、温升或触摸延迟已经测量。

## 三、构建与设备验证边界

本轮尝试执行：

```text
./gradlew :app:compileDebugKotlin --offline --no-daemon
```

构建未能进入 Gradle/Kotlin 编译阶段。Gradle Wrapper 仍需从既有地址下载 `gradle-8.11.1-all.zip`，当前环境对 `mirrors.cloud.tencent.com` 返回 `UnknownHostException`。本轮没有更换镜像源；当前环境也未配置可用 Android SDK。因此：

- Kotlin/Compose 编译状态：未验证。
- APK 构建、安装和运行：未验证。
- 60/90/120Hz FrameTiming、Macrobenchmark、真实掉帧率、内存峰值、温升与耗电：未测量。

## 四、下一步设备验收建议

在有 Android SDK 且能下载原 Gradle 分发包的环境中，先运行 `:app:compileDebugKotlin` 与 `:app:assembleDebug`。再选择 60Hz 中低端设备和 120Hz 设备，测量：音乐发现页/歌单长列表快速滚动、封面冷缓存与热缓存、文件管理器 1k/5k 项目录滚动、Widget Center 预览打开和切换。建议记录 FrameTiming 的 P50/P90/P95、慢帧比例、Java/Kotlin heap 与 native bitmap 内存；对照 Round77 基线决定是否继续改动列表分页和高模糊背景。

## 五、本轮文件范围

- `app/src/main/java/com/toolbox/allinone/media/SongCoverImage.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/FileBrowserScreen.kt`
- `app/src/main/java/com/toolbox/allinone/widget/WidgetCenterScreen.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicLibraryScreen.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicHistoryScreen.kt`
- `tools/test_round78_performance.py`
- `reports/ROUND78_PERFORMANCE_OPTIMIZATION_20261104.md`
- `docs/release/VERSION_2_2_CHANGELOG.md`

没有修改 Gradle 依赖版本、仓库/镜像配置、minSdk/targetSdk 或其他工程的源码。
