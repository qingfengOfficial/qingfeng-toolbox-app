# Round275：视频 HLS/DASH 离线缓存与缓存播放

日期：2026-12-13
状态：源码完成，静态审计与 Kotlin 编译通过；未真机验收、未打包 APK。

## 做了什么

视频离线下载此前只接受 MP4/MKV/MOV/WebM/AVI/TS 单文件直链，`VideoDownload.kt` 明确拒绝 `.m3u8/.mpd/.ism/.isml`，队列文案也写着“HLS/DASH 暂不进入离线队列”。本轮把 HLS/DASH 做成真实可用的 Media3 离线缓存链路，而不是只改入口文案。

### 1. 新增 Media3 离线缓存内核

新增 `media/VideoOfflineDownloads.kt`：

- `SimpleCache` + `StandaloneDatabaseProvider` + `DownloadManager`，缓存目录为应用私有 `filesDir/video_offline`，不写 MediaStore。
- `DownloadHelper.forMediaItem()` 解析 HLS（`application/x-mpegURL`）与 DASH（`application/dash+xml`）清单，生成 `DownloadRequest`，用 `copyWithId()` 固定 `v_<sha256前16字节>` 作为任务 ID。
- `DownloadService.sendAddDownload()` 入队，`sendRemoveDownload()` 取消/删除。
- `DownloadIndex` 读回 queued/downloading/stopped/completed/failed 状态、已下载字节、总长度与失败原因。
- 播放时用 `DownloadHelper.createMediaSource(request, CacheDataSource.Factory)`，从缓存读分片；不再把 `offline://` 当成普通 URI。
- 请求头按 manifest 的 `scheme://host:port` 注册，通过 `ResolvingDataSource` 注入分片请求；请求头不写入队列 JSON。最多保留 32 个 origin，避免长期驻留。
- 单文件下载路径完全保留：`enqueueVideoDownload()` 仍走系统 `DownloadManager`，仍保存到 `Movies/清风影厅`。

### 2. 新增前台下载服务

新增 `media/VideoOfflineDownloadService.kt`：

- 继承 Media3 `DownloadService`，`foregroundServiceType="dataSync"`，`exported=false`。
- 使用 `DownloadNotificationHelper` 与自定义通知渠道 `video_offline_downloads`，显示真实缓存进度。
- `getScheduler()` 使用本地 no-op scheduler：不在后台偷偷调度，不新增 JobScheduler/开机广播权限；进程被杀后未完成任务由用户再次打开队列时继续（Media3 数据库保留任务）。

### 3. 队列与播放页接入

- `VideoDownloadTask` 新增 `kind`（`PROGRESSIVE` / `OFFLINE`）与 `offlineId`；队列 JSON 同步持久化。
- `refreshVideoDownloads()` 分流：单文件任务查系统 `DownloadManager`，离线任务查 Media3 `DownloadIndex`；完成后单文件导入本地片库，HLS/DASH 只标记为可播放缓存，不伪造“已保存到相册”。
- 本地页在存在进行中任务时每 2 秒自动刷新，任务结束后自动停止，不空转。
- 取消/移除离线任务会同时移除 Media3 下载记录与缓存。
- 播放页识别 `offline://<id>`，用缓存 MediaSource 播放；缓存缺失时提示“离线缓存不存在或不完整”，不崩溃。
- 队列 UI 显示“HLS/DASH 缓存 · 状态 · 进度/大小”，空态文案改为支持单文件与清单两类，并明确 HLS/DASH 存在应用私有空间。

### 4. 静态审计

新增 `tools/audit_video_offline.py`，25 项检查覆盖：离线内核类、DownloadHelper/DownloadService/SimpleCache、MIME、缓存播放、Manifest 服务声明、队列字段与状态读回、取消清理、播放页分流、旧文案移除。结果 25/25。

## 怎么验的

```bash
cd /home/user/Doubao/chats/38458298403296514/src
python3 tools/audit_video_offline.py
# 25/25 passed

export JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2
export PATH=$JAVA_HOME/bin:$PATH
./gradlew :app:compileDebugKotlin --offline --no-daemon --console=plain \
  -Dorg.gradle.jvmargs="-Xmx1792m -XX:MaxMetaspaceSize=512m -XX:ReservedCodeCacheSize=128m -Dfile.encoding=UTF-8"
# BUILD SUCCESSFUL
```

任务检查器 `run round275-video-offline` 两条验收命令均通过，日志在 `.tasks/round275-video-offline/verify.log`。

## 没做什么 / 风险

- **未真机验收**：当前环境无 ADB 设备、无模拟器，HLS/DASH 实际下载、缓存播放、通知进度、取消清理都没有在真机跑过；只做了源码静态审计与 Kotlin 编译。
- **不支持 DRM（Widevine）与直播 HLS**：Media3 DownloadHelper 对直播清单会失败并标记 FAILED，不会卡住队列。
- **不导出缓存到相册**：HLS/DASH 是多文件缓存，合并导出需要转码/封装，本轮不做；UI 只写“离线缓存”，不写“已保存到相册”。
- **进程死亡后的继续下载**：no-op scheduler 不主动重启任务；任务记录保留，用户重新打开本地页时可继续/重试。没有新增 JobScheduler 与开机广播权限。
- **请求头只在当前进程内复用**：带鉴权的清单在进程重启后缓存播放可能失败，需要重新下载；请求头不落盘是安全取舍。
- **未改版本号、未打包 APK**：只做源码与编译验证，`versionName/versionCode` 未动。
- 既有 `docs/AI_DEVELOPMENT_MASTER_GUIDE.md` 的 LocalSend 旧引用仍未清理（Round274 已知文档残留，与本轮无关）。
