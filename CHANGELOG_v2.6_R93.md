# 清风工具箱 v2.6 — R93 音乐缓存设置（边听边缓存 / 动态上限 / 无上限与清理）

- 日期：2026-12-25
- 版本：2.6 / versionCode 26（不变）
- 工具中心：125 项（不变）
- 类型：参考 Voyage 1.1.5 `music_cache_*` 13 条中文文案语义，自有 Kotlin/Compose 实现；未复制 APK 代码或资源
- 验证状态：未编译 / 未打包（未运行 Gradle 编译 / 单测），未真机安装，未使用平台浏览器；仅静态测试与回归

## 新增文件

- `app/src/main/java/com/toolbox/allinone/media/MusicCache.kt`（纯 Kotlin，仅 `java.util.Locale` 与 `kotlin.math.roundToInt`）：
  - `MusicCacheText`：`music_cache_*` 13 条中文文案（9 条静态 + `range` / `reserve` / `tooLarge` / `tooSmall` 四个模板）；另补充标题、当前占用、自定义弹窗、清除确认、关闭开关提示等自有文案。
  - `MusicCacheConfig(enabled = true, limitBytes = 512 MB)`：默认保持旧行为。
  - `MusicCacheRules`：`MIN_BYTES = 64 MB`、`MAX_BYTES = 2 GB`、`DEFAULT_BYTES = 512 MB`、`RESERVE_BYTES = 512 MB`、`PRESETS_BYTES = 128 MB / 256 MB / 512 MB / 1 GB`；`normalizeLimitBytes`（脏值回落默认、`<= 0` 表示无上限）、`formatBytes`、`parseMegabytes`、`validateMegabytes`、`errorMessage`、`rangeText`、`reserveText`、`effectiveLimitBytes`（无上限时按 `currentCacheBytes + usableSpaceBytes - 512 MB` 计算实际驱逐上限）。
  - `MusicCacheRuntime`：`@Volatile enabled/limitBytes` 运行时配置快照。
- `app/src/main/java/com/toolbox/allinone/media/MusicCacheEvictor.kt`：
  - `DynamicMusicCacheEvictor(maxBytesProvider: (currentCacheBytes: Long) -> Long)` 实现 Media3 1.5.1 `CacheEvictor`。
  - `requiresCacheSpanTouches() = true`；`onStartFile` 按写入长度预驱逐，`onSpanAdded` / `onSpanTouched` 维护按 `lastTouchTimestamp` 排序的 `TreeSet<CacheSpan>` 并在超限时 `cache.removeSpan`；`maxBytesProvider` 每次实时读取，不释放/重建 `SimpleCache`。回调在 SimpleCache 缓存锁内触发，内部不再额外加锁避免跨锁死锁。
- `app/src/main/java/com/toolbox/allinone/media/MusicCacheSheet.kt`：
  - `MusicCacheStore`：本机 `qf_music_cache` 保存 `enabled` 与 `limit_bytes`。
  - `saveAndApplyMusicCacheConfig`：保存后调用 `media.refreshMusicCachePolicy()` 立即应用并返回新配置。
  - `MusicCacheSheet`：`ModalBottomSheet` 面板，包含「边听边缓存」开关与描述、缓存上限 2 列选项（128 MB / 256 MB / 512 MB / 1 GB / 无上限 / 自定义）、范围与系统保留空间说明、自定义 MB 弹窗（空/非整数/过小/过大提示）、当前音频缓存占用（0 显示「暂无缓存」）、清除缓存二次确认与「缓存已清除」提示。

## 修改文件

- `app/src/main/java/com/toolbox/allinone/data/media/MediaPlaybackRepository.kt`：
  - 移除固定 `LeastRecentlyUsedCacheEvictor(512 MB)`，改用 `DynamicMusicCacheEvictor`；`init` 读取 `MusicCacheStore.load` 写入 `MusicCacheRuntime`。
  - 数据源改为 `CacheDataSource.Factory` + `DefaultDataSource.Factory` 上游工厂 + `DataSource.Factory` 开关门控：`MusicCacheRuntime.enabled` 为 true 走缓存读写，关闭时直接走上游，下次创建数据源生效。
  - `refreshMusicCachePolicy()`：重新读取配置，固定上限时按 `musicCache.keys` 逐个 `removeResource` 直到 `cacheSpace <= limit`；无上限不主动裁剪。
- `app/src/main/java/com/toolbox/allinone/domain/MediaRepository.kt`：新增 `refreshMusicCachePolicy(): Long = musicCacheSizeBytes()` 默认方法。
- `app/src/main/java/com/toolbox/allinone/media/MusicMineScreen.kt`：
  - 「我的 → 偏好与维护」新增「缓存设置」入口，打开 `MusicCacheSheet`。
  - 原有「清除缓存」先调用 `container.media.clearMusicCache()` 安全移除音频缓存，再递归删除其余临时缓存并跳过 `music_cache` 目录，避免绕过 SimpleCache 索引直接删文件。
- `app/src/main/java/com/toolbox/allinone/media/MusicApiSettingsSheet.kt`：缓存区注释更新为「R93 起上限可在缓存设置动态调整，默认 512MB」。
- `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt`、`ui/screens/OpenSourceScreen.kt`、`README.md`：新增 R93 公告、开源参考分组与当前版本条目。

## 文案映射（Voyage 1.1.5 `music_cache_*`，13 条）

| 键 | 中文 | 使用位置 |
| --- | --- | --- |
| `music_cache_clear` | 清除缓存 | 当前占用卡片右侧按钮 |
| `music_cache_cleared` | 缓存已清除 | 确认清除后的提示 |
| `music_cache_confirm` | 确定 | 清除确认主按钮与面板底部关闭按钮 |
| `music_cache_custom` | 自定义 | 上限网格自定义项 |
| `music_cache_empty` | 暂无缓存 | 当前占用为 0 时显示 |
| `music_cache_limit` | 缓存上限 | 上限区标题 |
| `music_cache_range` | 可设 %1$s 至 %2$s | 上限说明与自定义弹窗提示（64 MB 至 2 GB） |
| `music_cache_reserve` | 不设上限时仍为系统保留 %1$s 可用空间 | 上限说明与自定义弹窗提示（512 MB） |
| `music_cache_toggle` | 边听边缓存 | 开关标题 |
| `music_cache_toggle_desc` | 缓存已播放的歌曲、歌词与封面 | 开关描述 |
| `music_cache_too_large` | 不能大于 %1$s | 自定义校验过大提示（不能大于 2 GB） |
| `music_cache_too_small` | 不能小于 %1$s | 自定义校验过小提示（不能小于 64 MB） |
| `music_cache_unlimited` | 无上限 | 上限网格无上限项 |

模板占位符在 Kotlin 中写 `%1\$s`，通过 `String.format(Locale.ROOT, ...)` 输出与原文一致。

## 行为与边界

- 默认配置：开启 + 512 MB（与 R93 前固定行为一致）；配置存本机 `qf_music_cache`，不新增权限/Service/依赖/资产/路由。
- 固定上限：`DynamicMusicCacheEvictor` 实时读取上限，后续缓存写入按 LRU 驱逐；把上限从较高值调低时，`refreshMusicCachePolicy()` 立即按 key 移除已有缓存直到不超限。
- 无上限：驱逐器按 `当前缓存 + 可用空间 - 512 MB` 计算实际上限，保留 512 MB 系统可用空间；该计算只在无上限模式且触发驱逐时查询 `cacheDir.usableSpace`。
- 自定义上限：只接受正整数 MB，范围 64–2048 MB；空/非数字提示「请输入整数（MB）」，过小/过大分别使用原文案；保存成功提示「上限已保存」。
- 关闭「边听边缓存」：不删除已有缓存，只是后续新建数据源直接走上游；正在播放曲目已建立的缓存数据源可能继续到重新建链为止。重新开启后恢复走缓存。
- 清除缓存：二次确认后调用既有 `clearMusicCache()`（按 key 安全移除，可在播放中执行），不影响收藏、歌单、下载文件与播放队列；原「清除缓存」临时缓存入口改为先清音频缓存并跳过 `music_cache` 目录。
- 文案边界：参考文案「缓存已播放的歌曲、歌词与封面」逐字保留；实际开关与上限只控制音频流缓存（`CacheDataSource`），歌词与封面缓存仍由既有 `MusicLyricsCache` / 封面加载机制管理，不随「缓存设置」改变。清除音频缓存也不会清空歌词/封面缓存。
- 播放器缓存实例不重建：避免 R92 决策中提到的播放中释放/删除缓存目录导致读端异常或半截数据的风险。
- 未新增工具（125 项）、未新增依赖/权限/Service/资产，未修改 Manifest / Gradle / 路由 / Room schema；版本保持 2.6 / 26；未复制 APK 内代码或资源。

## 验证与风险

- `tools/test_round323_music_cache.py`：13 条文案逐字、Python 镜像规则（上限归一、MB 校验、字节格式化、无上限空间公式、配置默认值）、模型/驱逐器/面板/仓库/我的页契约、文档/公告/开源/README/版本/工具数/Manifest/Gradle、括号配平与长程节点检查。
- 回归：`test_round322_music_queue_panel.py`、`test_round321_music_playlists.py`、`test_round320_music_queues.py`、`test_round319_music_sleep.py`、`test_round318_music_report.py`。
- 编译风险：`DynamicMusicCacheEvictor` 依据本机 Media3 1.5.1 `media3-datasource-1.5.1.aar` 常量池核对 `CacheEvictor` / `CacheSpan` / `Cache` 方法签名；`DataSource.Factory` SAM 转换、`CacheSpan.lastTouchTimestamp/length` 字段与 `requiresCacheSpanTouches()` 的 Kotlin 覆写尚未经 Gradle 编译验证，需授权后实测。
- 长程：`lh validate`、`长任务门禁.py --can-stop --json`、`校验索引.py`；详见 `reports/ROUND323_R93_VOYAGE_MUSIC_CACHE_20261225.md`。
## 文档

- 本文件：`CHANGELOG_v2.6_R93.md`；开发报告：`reports/ROUND323_R93_VOYAGE_MUSIC_CACHE_20261225.md`；经验：`qingfeng-toolbox-r93-music-cache.md`。
