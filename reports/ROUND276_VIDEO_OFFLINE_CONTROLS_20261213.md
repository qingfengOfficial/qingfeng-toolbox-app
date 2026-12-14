# Round276：视频离线任务详情、速度/剩余时间与清单暂停恢复

日期：2026-12-13
状态：源码完成，静态审计与 Kotlin 编译通过；未真机验收、未打包 APK。

## 做了什么

Round275 已经能让 HLS/DASH 进入 Media3 离线缓存，但队列只显示“标题 + 状态 + 百分比”，看不到速度、剩余时间、保存位置和错误详情，也没有暂停/继续入口。本轮只深化离线队列，不改下载内核。

### 1. 队列速度与剩余时间

- `VideoDownloadTask` 新增 `bytesPerSecond`、`etaSeconds`，随队列 JSON 持久化。
- `refreshVideoDownloads()` 在每次刷新时用上一次采样计算：
  - `deltaBytes = 本次 bytesDownloaded - 上次 bytesDownloaded`
  - `elapsedSeconds = (now - 上次 updatedAt) / 1000`
  - 只有 `RUNNING`、时间差 ≥ 1 秒、字节有增长才计算速度；否则为 0，不显示假速度。
  - `ETA = (totalBytes - bytesDownloaded) / bytesPerSecond`；总大小未知时显示“—”。
- 队列行和详情都显示速度、剩余时间；刷新仍由本地页的 2 秒轮询驱动。

### 2. 任务详情弹窗

- 点队列行或信息图标打开 `AlertDialog`，展示：
  - 类型（单文件下载 / HLS/DASH 离线缓存）
  - 状态、进度（百分比 + 已下载/总大小）
  - 速度、剩余时间
  - 创建时间（旧记录无时间显示“未知”）
  - 保存位置（`relativePath`）
  - 地址（最多 4 行，支持复制到系统剪贴板）
  - 错误（仅失败任务显示）
- 动作按状态匹配：完成可播放/移除缓存记录，进行中可取消任务，失败可移除记录；关闭弹窗不改变任务状态。
- 地址只显示/复制，不写入日志、不上传。

### 3. 清单缓存暂停/继续

- Media3 1.5.1 只有队列级 `pauseDownloads()` / `resumeDownloads()`，没有单任务暂停 API；系统 `DownloadManager` 也没有 pause/resume。
- 新增 `VideoOfflineDownloads.pauseAll()` / `resumeAll()`，通过 `DownloadService.sendPauseDownloads()` / `sendResumeDownloads()` 控制清单缓存。
- 队列标题下增加“暂停全部清单”“继续全部清单”，只在存在 `KIND_OFFLINE` 任务时显示；单文件下载不受影响。
- UI 明确写“全部”，不伪造单任务暂停；也不会用“取消并重下”冒充暂停。

### 4. 静态审计

新增 `tools/audit_video_offline_controls.py`，38 项检查覆盖字段、持久化、速度/ETA 公式、首次刷新保护、详情字段、复制地址、状态动作、暂停/继续 API 与页面回调。结果 38/38。

## 怎么验的

```bash
cd /home/user/Doubao/chats/38458298403296514/src
python3 tools/audit_video_offline_controls.py
# 38/38 passed
python3 tools/audit_video_offline.py
# 25/25 passed，确认 Round275 未回归

export JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2
export PATH=$JAVA_HOME/bin:$PATH
./gradlew :app:compileDebugKotlin --offline --no-daemon --console=plain \
  -Dorg.gradle.jvmargs="-Xmx1792m -XX:MaxMetaspaceSize=512m -XX:ReservedCodeCacheSize=128m -Dfile.encoding=UTF-8"
# BUILD SUCCESSFUL
```

任务检查器 `run round276-video-offline-controls` 验收命令通过后，日志写入 `.tasks/round276-video-offline-controls/verify.log`。

## 没做什么 / 风险

- **未真机验收**：当前无 ADB 设备/模拟器，详情弹窗、复制地址、速度采样、暂停/继续都没有真机操作记录。
- **速度是采样估算**：2 秒刷新一次，首次刷新速度为 0；不与系统网络监控完全一致，网络抖动时可能跳变。
- **暂停/继续是队列级**：会同时影响所有 HLS/DASH 清单缓存任务；单文件 MP4 下载不受影响，但不能按单个清单任务暂停。
- **暂停状态依赖刷新**：点击后先刷新一次，Media3 状态回写可能有短暂延迟；状态最终以 `DownloadIndex` 为准。
- 未改版本号、未打包 APK、未做全量 QA；只验证了本轮直接相关审计与 Kotlin 编译。
