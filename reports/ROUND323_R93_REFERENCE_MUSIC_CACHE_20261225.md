# ROUND323 — R93 Voyage 1.1.5 音乐缓存设置（边听边缓存 / 动态上限 / 无上限与清理）

- 日期：2026-12-25
- 版本：2.6 / versionCode 26（未改）
- 工具中心：125 项（未改）
- 约束：未运行 Gradle 编译/单测/打包，未真机安装，未使用平台浏览器，未复制 Voyage APK 代码或资源

## 1. 选型与候选比较

实读 `/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml` 剩余音乐分组：

| 分组 | 条数 | 结论 |
| --- | ---: | --- |
| `music_cache_*` | 13 | **本轮选用**：既有 `MediaPlaybackRepository` 已用 `SimpleCache` 缓存音频并已有安全清理 `clearMusicCache()`，只需把固定 512 MB 改为动态上限并补开关/上限 UI，纯本机、无新权限/Service/依赖 |
| `music_reminder_*` | 18 | 需新增定时提醒调度/通知与重复规则，涉及既有闹钟模块边界与权限/广播组件，静态无法验证 |
| `music_import_*` | 16 | 依赖外部歌单平台链接解析与在线接口，无法离线验证且需联网 |
| `music_background_*` | 20 | 系统自启动/电池优化/通知设置页与前台服务行为，依赖真实系统设置页 |
| `music_focus_*` | 27 | 音频焦点/通话/耳机断开/恢复策略，需真机音频焦点与系统通话事件验证 |
| `music_status_*` | 25 | 状态栏歌词依赖第三方 SuperLyric 服务与插件，无法静态验证 |

关键前置事实：`MediaPlaybackRepository` 原固定 `LeastRecentlyUsedCacheEvictor(512L * 1024 * 1024)`；`clearMusicCache()` 已有按 key `removeResource` 的播放中安全清理；`MusicMineScreen` 的「清除缓存」则直接递归删除 `cacheDir` 全部内容（会绕过 SimpleCache 索引删到 `music_cache`，R93 一并改为先安全清理音频缓存并跳过该目录）。

## 2. 实现摘要

### 2.1 纯模型 `media/MusicCache.kt`

- `MusicCacheText`：13 条 `music_cache_*`（9 条静态 + 4 条模板：`range` / `reserve` / `tooLarge` / `tooSmall`），模板 Kotlin 写 `%1\$s`，用 `String.format(Locale.ROOT, ...)`。
- `MusicCacheConfig(enabled = true, limitBytes = 512 MB)`：默认与旧行为一致。
- `MusicCacheRules`：`MIN_BYTES=64MB`、`MAX_BYTES=2GB`、`DEFAULT_BYTES=512MB`、`RESERVE_BYTES=512MB`、`PRESETS_BYTES=[128MB,256MB,512MB,1GB]`；`normalizeLimitBytes`（`<=0` 统一为 `UNLIMITED_BYTES=-1`，非法值回落 512MB）、`formatBytes`（B/KB/MB/GB 最多 1 位小数，整数省略 `.0`）、`parseMegabytes`（只接受正整数 MB，上限 1,048,576 MB 防止溢出）、`validateMegabytes`（EMPTY/INVALID/TOO_SMALL/TOO_LARGE/OK）、`errorMessage`、`rangeText`、`reserveText`、`effectiveLimitBytes`（固定上限直接返回；无上限返回 `currentCacheBytes + usableSpaceBytes - RESERVE_BYTES` 且不小于 0）。
- `MusicCacheRuntime`：`@Volatile enabled/limitBytes`，由仓库初始化与保存设置时更新。

### 2.2 动态驱逐器 `media/MusicCacheEvictor.kt`

- 依据本机 `media3-datasource-1.5.1.aar` 常量池确认：`CacheEvictor` 含 `requiresCacheSpanTouches()`、`onCacheInitialized()`、`onStartFile(Cache, String, long, long)` 及继承的 `onSpanAdded/onSpanRemoved/onSpanTouched`；`CacheSpan` 有 `length`、`lastTouchTimestamp`、`compareTo`；`Cache` 有 `removeSpan`。
- 自实现 `DynamicMusicCacheEvictor(maxBytesProvider)`：`TreeSet<CacheSpan>` 按 `lastTouchTimestamp` 再按 `CacheSpan.compareTo` 排序；`onStartFile` 用写入长度预驱逐，`onSpanAdded` / `onSpanTouched` 在超限时驱逐最久未触碰片段；每次调用 maxBytesProvider 实时取上限，故不需释放/重建 SimpleCache。
- 回调在 SimpleCache 缓存锁内执行，内部 TreeSet 不额外加锁，避免 UI 线程与缓存锁交叉死锁（UI 侧即时裁剪改为 `removeResource`）。

### 2.3 界面与存储 `media/MusicCacheSheet.kt`

- `MusicCacheStore`：`qf_music_cache` 的 `enabled`（默认 true）与 `limit_bytes`（默认 512MB）；`saveAndApplyMusicCacheConfig` 保存后调用 `media.refreshMusicCachePolicy()`。
- 面板入口：`MusicMineScreen`「偏好与维护」新增「缓存设置」，原「清除缓存」保留用于封面/歌词/临时缓存并修正为跳过 `music_cache`。
- UI：`ModalBottomSheet` + 开关（`QfSwitch`）、2 列上限网格（128MB / 256MB / 512MB / 1GB / 无上限 / 自定义）、`rangeText` 与 `reserveText` 说明、自定义 `AlertDialog` + `OutlinedTextField`（校验并显示原文案）、当前占用卡片（0 显示「暂无缓存」）、二次确认清除与「缓存已清除」提示、底部「确定」关闭。

### 2.4 仓库接线

- `MediaPlaybackRepository`：
  - `init` 读取 `MusicCacheStore.load` → `MusicCacheRuntime.update`。
  - `musicEvictor`：固定上限直接返回配置值；无上限时才查询 `cacheDir.usableSpace`，经 `MusicCacheRules.effectiveLimitBytes` 计算。
  - `musicCacheDataSourceFactory` 与 `musicCacheUpstreamFactory` 之上包一层 `DataSource.Factory { if (enabled) cached else upstream }`，关闭开关后下次创建数据源即不走缓存。
  - `refreshMusicCachePolicy()`：重读配置并更新运行时；固定上限时遍历 `musicCache.keys` 逐个 `removeResource` 直到 `cacheSpace <= limit`；无上限不主动裁剪。
- `MediaRepository` 增加默认方法 `refreshMusicCachePolicy()`（默认返回 `musicCacheSizeBytes()`），兼容非音乐仓库实现。

## 3. 行为与边界

1. 默认开启 + 512 MB，保持旧行为；配置可随时恢复默认（选择 512 MB + 开启）。
2. 上限范围 64 MB–2 GB；预设 128/256/512/1024 MB + 无上限 + 自定义；越界使用原文案提示。
3. 无上限不是无限占盘：按 `当前缓存 + 可用空间 - 512 MB` 实时计算驱逐上限，为系统保留 512 MB。
4. 关闭边听边缓存只在后续创建数据源时生效，不删除已有缓存，不打断当前已建立的缓存读端。
5. 固定上限调低立即按 key 安全移除超出缓存；无上限不主动驱逐已有文件。
6. 清除音频缓存走 `clearMusicCache()`，播放中安全；不影响收藏、歌单、下载与队列。
7. 文案「缓存已播放的歌曲、歌词与封面」逐字保留；实现边界是开关与上限仅控制音频流缓存，歌词/封面仍由既有缓存机制管理（报告与 README 如实说明）。

## 4. 验证

- 新增 `tools/test_round323_music_cache.py`：文案逐字、Python 镜像规则、源码契约、旧固定驱逐器移除检查、文档/公告/开源/README/版本/工具数/Manifest/Gradle、括号配平、长程节点与 loop-state 检查。
- 回归：R92–R88 音乐模块静态测试。
- 长程：`lh validate`、`长任务门禁.py --can-stop --json`、`校验索引.py`、`.tmp` 清理。

## 5. 未完成 / 风险

- 未运行 Gradle 编译、单测、打包，未真机安装，未使用平台浏览器。
- `DynamicMusicCacheEvictor` 与 `DataSource.Factory` 门控为首次接入 Media3 1.5.1 的 `CacheEvictor` 自定义实现；静态签名依据 aar 常量池，仍需编译与真机验证。
- 无上限模式在缓存写入时查询 `cacheDir.usableSpace`，若极端低存储下 `effectiveLimitBytes` 归零，驱逐器会优先保留系统空间（可能频繁回源，需真机观察）。
- 关闭开关不影响已打开数据源；UI 未显示「当前是否正在缓存」，仅显示开启状态。
- 仅音频缓存受新面板管理，歌词/封面缓存仍由旧机制与旧「清除缓存」入口管理。