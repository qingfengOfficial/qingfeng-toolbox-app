# Round162 音乐模块增强（2.6.8 / versionCode 36）

日期：2026-12-06  
状态：源码已改，**未编译、未实机验证**（遵守“未说编译不要跑 Gradle”）。

## 本轮目标

音乐模块已有发现、歌单、本地、收藏、我的、播放器、下载、歌词、均衡器和多音源链路，本轮不再铺新入口，集中补“长时间使用才会暴露”的体验缺口：

1. 睡眠定时只对播放页有效；
2. 倍速每次切歌/重进 App 都回到 1.0x；
3. 拔耳机后从外放继续响；
4. 本地库只有一条平铺歌曲列表，搜索/排序/分组都弱；
5. 收藏页只有列表，没有播放全部和检索，且列表顶部有一大段空白。

## 1. 全局睡眠定时器

新增 `MusicSleepTimer.kt`：

- 进程级单例，状态 `activeMinutes: StateFlow<Int>`，不随 `MediaPlayerScreen` 销毁而取消；退出播放页、切到后台仍计时。
- 到时前最后 20 秒把 ExoPlayer 音量线性降到 0，再 `pause()`；取消或到点后恢复 `volume = 1f`。
- 播放页底栏「定时」显示当前分钟数（如 `定时 20分`），设置后不是无状态按钮。
- 播放页和「更多」面板共用同一个 `applySleep(minutes)`，避免两套计时器；用户主动 `stop()` 关闭播放时同步取消定时，避免下一次播放被旧定时器误暂停。

涉及：`MusicSleepTimer.kt`（新增）、`MediaPlayerScreen.kt`。

## 2. 倍速记忆

新增 `MusicPlaybackPreferences.speed / saveSpeed`：

- `setQueue`、队列恢复、音频 `setMedia` 都读取上次倍速；
- `setSpeed` 只改当前播放器，不每帧写盘；
- 播放页 Slider 的 `onValueChangeFinished` 才落盘，避免拖动时每帧写 SharedPreferences；
- 视频/非音频媒体固定 1x，避免音乐倍速污染视频；
- 播放页元数据行在倍速不为 1x 时显示 `1.5x` 标签。

涉及：`MusicPlaybackPreferences.kt`、`MediaPlaybackRepository.kt`、`MediaPlayerScreen.kt`。

## 3. 拔耳机/蓝牙断开自动暂停

`MusicPlaybackService` 动态注册 `ACTION_AUDIO_BECOMING_NOISY`：

- ExoPlayer 的音频焦点只处理来电/导航播报等打断，不处理耳机拔出；
- 收到广播后 `media().pause()`；
- 用 `ContextCompat.registerReceiver(..., RECEIVER_NOT_EXPORTED)`，`onDestroy` 反注册；注册失败只记日志，不崩。

涉及：`MusicPlaybackService.kt`。

## 4. 本地音乐库：分组 + 排序 + 队列顺序

`MusicLibraryScreen` 重做列表层：

- 四种视图：歌曲 / 歌手 / 专辑 / 文件夹；
- 分组头显示名称与歌曲数，专辑头附带歌手；
- 排序：标题、歌手、专辑、时长、最近添加；
- 搜索同时匹配歌名、歌手、专辑、文件夹路径；
- 播放队列使用“当前分组 + 排序 + 搜索后的可见列表”，播放器上一首/下一首与用户眼前顺序一致；
- 去掉列表顶部重复的 `116dp` 空白：搜索框、分组 chips、排序、播放全部在 `LazyColumn` 外，第一首歌紧接按钮出现；
- 扫描新增 `DATE_ADDED`、`RELATIVE_PATH` 字段，供“最近添加”和文件夹视图使用；
- 分组/排序结果用 `remember` 缓存，菜单展开等无关重组不再重复分组上千首歌。

涉及：`MusicLibraryScreen.kt`。

## 5. 收藏页：播放全部 + 收藏内搜索

- 标题右侧新增「播放全部」，直接以完整收藏列表建队列；
- 新增收藏内搜索（歌名/歌手/专辑）与筛选空态；
- 列表 key 改为 `id + title`，取消收藏后不再因 index 变化错位；
- 去掉标题与第一首之间叠加的 `116dp` 空白，`LazyColumn` 改为 `weight(1f)` 占满剩余高度。

涉及：`MusicCloudScreen.kt`。

## 6. 搜索结果收藏

- 单曲搜索结果行新增收藏心形按钮，状态与发现页/播放页共用 `MusicFavorites`；
- 不改变原有“点行播放”的行为，心形按钮独立消费点击。

涉及：`MusicSearchScreen.kt`。

## 设计对照

`reports/reference/music_round162_mock.png`  
三联 390×844：本地分组视图 / 收藏检索 / 播放页定时渐弱与 1.5x 标签。

## 未做 / 下一轮候选

- 在线队列的“下一首播放 / 插队”需要扩 `MediaRepository` 的 insert API，本轮只保证追加队列和分组顺序。
- 睡眠定时只在进程存活期间有效；进程被杀后不恢复，若要跨进程需要 WorkManager/AlarmManager 持久化。
- 没有做交叉淡入淡出（crossfade），当前只做定时结束渐弱。
- 没有实机验证；建议下一轮先在 ≥8GB 机器上出 APK，再回归：定时器离开播放页、切歌倍速保持、拔耳机暂停、本地库四种视图、收藏搜索。
