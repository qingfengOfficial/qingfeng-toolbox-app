# Round277：视频离线任务排序、批量清理与缓存占用

日期：2026-12-13
状态：源码完成，静态审计与 Kotlin 编译通过；未真机验收、未打包 APK。

## 做了什么

Round276 已经补齐任务详情、速度/剩余时间和清单暂停/继续。本轮把离线队列的“维护层”补齐：任务多了以后可以按最新/大小/状态排序，可以批量清理完成/失败记录，并能在队列标题看到 HLS/DASH 应用私有缓存占用。

### 1. 任务排序

- 队列新增 `DownloadSort`：`NEWEST` / `LARGEST` / `STATUS`。
- “最新”按 `createdAt` 降序；“最大”按 `totalBytes` 降序、同大小再按创建时间；“状态”按运行中 → 排队 → 暂停 → 失败 → 完成排序。
- 排序只作用于展示列表 `orderedTasks`，不改 `VideoDownloadStore` 持久化顺序；重进视频中心恢复“最新”。
- 队列增加 `QfFilterChip` 三个排序芯片；只显示当前排序下的前 8 条，底部仍显示总数。

### 2. 批量清理

- 新增 `clearFinishedVideoDownloads(context)`：一次读取任务、筛出 DONE/FAILED、清理离线缓存、最后一次写入剩余任务。
- HLS/DASH 任务同时调用 `VideoOfflineDownloads.remove()` 与 `removeFromCache()`；单文件任务只删队列记录，不删除 `Movies/清风影厅` 文件。
- 只有存在完成/失败任务时才显示“清理完成/失败 N”；点击先弹确认框，文案明确“HLS/DASH 缓存会删除，单文件保留”。
- 不删除进行中、暂停中的任务；单个缓存删除失败不影响其余任务。

### 3. 缓存占用

- `VideoDownloadRefresh` 新增 `offlineCacheBytes`，由 `VideoOfflineDownloads.cacheSizeBytes()` 读取 Media3 `SimpleCache.cacheSpace`。
- 缓存目录不存在时直接返回 0，不打开 `SimpleCache`/数据库，避免从未使用离线缓存的用户被初始化缓存。
- 队列有清单任务时标题显示“缓存 X”；取消、移除、批量清理后同步刷新数字。
- 这里的缓存只统计 HLS/DASH 应用私有缓存，不含 `Movies/清风影厅` 单文件占用。

### 4. 静态审计

新增 `tools/audit_video_offline_sort_clean.py`，29 项检查覆盖排序枚举/分支、展示排序不改 Store、批量清理范围、离线缓存删除、单文件保留文案、确认框、缓存大小读取与页面同步。结果 29/29。

## 怎么验的

```bash
cd /home/user/Doubao/chats/38458298403296514/src
python3 tools/audit_video_offline_sort_clean.py
# 29/29 passed
python3 tools/audit_video_offline_controls.py
# 38/38 passed，Round276 未回归
python3 tools/audit_video_offline.py
# 25/25 passed，Round275 未回归

export JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2
export PATH=$JAVA_HOME/bin:$PATH
./gradlew :app:compileDebugKotlin --offline --no-daemon --console=plain \
  -Dorg.gradle.jvmargs="-Xmx1792m -XX:MaxMetaspaceSize=512m -XX:ReservedCodeCacheSize=128m -Dfile.encoding=UTF-8"
# BUILD SUCCESSFUL
```

任务检查器 `run round277-video-offline-sort-clean` 两条验收命令通过，日志在 `.tasks/round277-video-offline-sort-clean/verify.log`。

## 没做什么 / 风险

- **未真机验收**：当前无 ADB 设备/模拟器，排序切换、批量清理、缓存数字刷新都只做了源码审计和 Kotlin 编译。
- **排序不持久化**：重进视频中心恢复“最新”；如果要多页面记住排序，需要写 SharedPreferences，本轮未做。
- **缓存占用是 Media3 缓存统计**：只含 HLS/DASH 应用私有缓存，不含单文件 `Movies/清风影厅`；重复下载失败/残留可能让数字与文件管理器不完全一致。
- **批量清理不可撤销**：确认后删除 DONE/FAILED 记录与离线缓存；单文件本身不删，但队列记录无法恢复。
- 未改版本号、未打包 APK、未做全量 QA。
