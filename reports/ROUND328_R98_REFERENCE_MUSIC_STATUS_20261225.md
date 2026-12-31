# ROUND328 · R98 状态栏歌词（music_status_*）实现报告

- 日期：2026-12-25
- 工程：`/home/user/Doubao/chats/38458298403296514/src`
- 参考：Voyage 1.1.5 `music_status_*` 共 25 条中文文案（仅语义参考，未复制 APK 代码/资源）

## 1. 目标与拆解
1. 逐字落地 25 条文案（20 条状态栏歌词 + 7 条播放状态错误中的重叠项）。
2. 用独立常驻通知实现状态栏歌词，接入播放状态 500ms tick 与歌词页。
3. 实现设置面板（显示、专辑、投放、制作信息、逐字、偏移、歌名回退、恢复默认）与 SuperLyric 只读探测。
4. 保持 2.6/26、工具 125、不新增依赖/权限/Service/资产，不运行 Gradle。

## 2. 实现

### 模型 `media/MusicStatus.kt`
- `MusicStatusText`：24 条静态文案 + `LYRICS_CONNECTED` 模板（`%1\$d`）+ 自有操作文案。
- `MusicStatusSettings` 九项；`MusicStatusRules` 清洗、错误映射、制作信息识别、歌词行选择（隐藏制作行时向前找最近非制作行）、逐字前缀、偏移（`positionMs - offsetMs`，与歌词页 `time + offset` 等价）、通知标题/正文。
- 纯 Kotlin/JVM，无 Android import。

### 持久化与运行时 `media/MusicStatusStore.kt` / `media/MusicStatusController.kt`
- `MusicStatusStore`：`SharedPreferences("qf_music_status")` 9 键，默认关闭，恢复默认写回 `MusicStatusSettings()`。
- `probeSuperLyric`：`Build.VERSION.SDK_INT < O` → `LYRICS_UNSUPPORTED`；反射 `android.os.ServiceManager.getService("super_lyric.v4")` 非空 → `CONNECTED` 版本 4；旧 `super_lyric` 或已安装 `com.hchen.superlyric` → `OUTDATED`；否则 `MISSING`。只读，不注册监听、不发布歌词。
- `MusicStatusLyricRuntime`：当前 URI + 歌词行内存缓存；`loadForTrack` 用 `MusicApiClient.songIdForUrl` → `MusicLyricsCache.get` / `lyricDetailedAny` → `MusicLyricsCache.put` → `LyricParser.parseMerged`；`MediaPlayerScreen` 歌词加载后同步。
- `MusicStatusNotifier`：通道 `music_status_lyric`（`IMPORTANCE_LOW`，无角标），通知 ID 1002，`NotificationCompat.Builder` 常驻/静默/仅提醒一次/公开可见；`lastSignature` 去重；`MusicStatusLyricRuntime.isShowing` 反映真实显示状态。
- `applySettings` / `resetSettings` 保存后读取 `AppContainer.from(app).media.state.value` 立即刷新通知，并在开启时后台补取当前歌词。

### 面板与接线
- `MusicStatusSheet.kt`：SuperLyric 状态卡 + 「重新检测」；「内容」区 7 个 `QfSwitch` 行（**无 Compose 提前返回**）；「状态栏偏移」−/+ 步进（±40dp）；「恢复默认」`AlertDialog` 确认；关闭；`正在显示` 标记。
- `MediaPlaybackRepository.publish()`：每 500ms tick 调用 `MusicStatusNotifier.update`，切歌时 `loadForTrack`。
- `MediaPlayerScreen.LyricsPage`：`LaunchedEffect(lyrics, audioUri, ...)` 同步歌词到运行时。
- `MusicMineScreen`：新增「状态栏歌词」入口与面板挂载。

## 3. 验证
- `python3 tools/test_round328_music_status.py`：25 条文案逐字、设置/规则镜像（制作信息、逐字、偏移、行选择）、持久化键、控制器/通知/探测 API 字符串、仓库与歌词页接线标记、公告/开源/README、工具 125、版本 2.6/26、括号配平；与 R97/R96/R95/R94 回归一并通过。
- 未运行 Gradle 编译/单测/打包与真机验证（用户约束）；通知实际展示、厂商状态栏折叠行为与 SuperLyric 真实服务探测需真机确认。

## 4. 边界与未做
- **SuperLyric**：不新增依赖/AIDL，不向 `com.hchen.superlyric` 发布歌词；仅反射 `ServiceManager.getService("super_lyric.v4" / "super_lyric")` 与包名存在性判断，`CONNECTED` 的版本 4 取自服务名而非 `getApiVersion()`。
- **状态栏偏移**：系统通知无法调整垂直位置，数值只持久化与面板回显。
- **投放时显示**：无投屏/投放状态检测，开关只保存，运行时 `isCasting = false`。
- **逐字歌词**：仅对有 `LyricWord` 时间的行生效，按 500ms tick 取已唱前缀；普通 LRC 回退整行。
- **播放错误文案**：7 条映射常量未改写既有 `MediaPlaybackRepository` 错误生成与 UI 提示链路，避免行为回归。
- 不新增依赖 / 权限 / Service / 资产；工具中心仍 125 项。
