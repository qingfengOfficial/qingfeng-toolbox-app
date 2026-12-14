# Round188：离线下载队列与本地片库

- 日期：2026-12-07
- 版本：v2.9.6 / versionCode 59
- 模块：清风影厅 / 离线下载
- 前置：Round187 HTML 规则源

## 1. 问题

此前播放页“下载到本机”只把任务交给 Android DownloadManager，应用内没有队列记录，下载完成后也不会自动进入本地片库；用户只能去系统通知或文件管理器里找文件。

## 2. 本轮新增

### 2.1 队列模型

新增 `VideoDownloadQueue.kt`：

- `VideoDownloadTask`：downloadId、标题、原始直链、文件名、相对路径、状态、创建/更新时间、已下载字节、总字节、错误、本地 URI。
- 状态：`PENDING`、`RUNNING`、`PAUSED`、`DONE`、`FAILED`。
- `VideoDownloadStore` 使用 `qf_video_downloads_v1` 保存最多 100 条任务。
- 只保存标题、直链、文件名、进度和本地 URI；不保存请求头、Cookie 或登录信息。

### 2.2 状态刷新与完成导入

`refreshVideoDownloads(context)`：

- 通过 DownloadManager 批量查询队列中的 downloadId。
- 同步已下载字节、总字节、暂停/失败/完成状态。
- 完成时优先使用 `getUriForDownloadedFile()` 获取内容 URI，回退到 `COLUMN_LOCAL_URI`。
- 完成文件通过 `VideoCenterStore.addLocalMedia()` 自动加入本地片库，`sourceLabel = "离线下载"`。
- 系统下载记录被清理时，旧任务标记失败并提示移除。
- 查询、解析和本地库写入都在 IO 线程执行。

### 2.3 播放页与媒体库

- 播放页“下载到本机”成功后写入队列，提示“已加入离线队列”，不再只说交给系统。
- 媒体库新增 `VideoDownloadQueueSection`：
  - 显示任务数、进行中数量、状态、百分比和字节数。
  - 支持刷新进度、取消任务、移除记录。
  - 完成项显示“播放”，可直接用本地内容 URI 播放。
  - 明确提示移除记录不会删除 `Movies/清风影厅` 中的文件。
- 进入媒体库时，如有进行中的任务自动刷新一次状态。
- 本地片库保留 `sourceLabel`，离线文件显示“本地媒体 · 离线下载”。

### 2.4 兼容性

- `VideoCenterStore.writeLocalLibrary()` 新增 `sourceLabel` 字段；旧条目没有该字段时回退为“本地文件”。
- `addLocalMedia()` 保留调用方传入的来源标签；系统选择器添加的本地文件仍显示“本地文件”。
- 下载格式限制沿用原有 `VideoDownload.kt`：仅 MP4、MKV、MOV、WebM、AVI、TS 等单文件直链；HLS/DASH 不进入队列。

## 3. 源码变更

- 新增 `app/src/main/java/com/toolbox/allinone/media/VideoDownloadQueue.kt`
- 修改 `app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt`
- 修改 `app/src/main/java/com/toolbox/allinone/media/VideoCenterStore.kt`
- 修改 `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt`
- 修改 `app/build.gradle.kts`

## 4. 验证

- `:app:compileDebugKotlin`：通过（首次接入与版本 bump 后各一次）。
- `:app:assembleDebug`：通过（BUILD SUCCESSFUL，4m 58s）。
- 产物：`app/build/outputs/apk/debug/app-arm64-v8a-debug.apk`，172 MB。
- `aapt2 dump badging`：`com.toolbox.allinone`，versionCode 59，versionName 2.9.6，minSdk 29，targetSdk 35。
- 离线质量门禁：XML 157/157 解析通过，Kotlin 525 个文件扫描，101 个 Composable 目的地无重复路由，146 个资源引用无未解析项；`style/Theme.ToolboxApp` 多限定符重复为项目既有告警。
- 未做真机下载进度、应用重启恢复、Android 10/13/15 DownloadManager URI 兼容性逐项验收。

## 5. 边界

- 队列是应用内元数据，不是独立下载引擎；实际传输、通知和断点续传由 Android DownloadManager 负责。
- DownloadManager 的 `COLUMN_LOCAL_URI` 在不同厂商 ROM 上可能是 content URI 或 file URI；只有 content URI 会自动进入本地片库。
- 原始直链过期后，已排队的任务可能失败；本轮不保存请求头，因此不会自动重试需要鉴权的地址。
- 移除队列记录不删除已下载文件；删除文件仍需文件管理器或系统下载管理器。

## 6. 下一步

1. P1：IPTV EPG + 健康巡检 + 多线路。
2. P1：发现/榜单/想看。
3. P2：短剧竖屏连续播放。
