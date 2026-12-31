# ROUND322 — R92 Voyage 1.1.5 播放队列面板（查找 / 分组 / 上限 / 收藏存歌单）

- 日期：2026-12-25
- 版本：2.6 / versionCode 26（不变）
- 工具中心：125 项（不变）
- 范围：参考 Voyage 1.1.5 `music_queue_*` 18 条中文文案，自有 Kotlin/Compose 实现
- 验证边界：未运行 Gradle 编译 / 单测 / 打包，未真机安装，未使用平台浏览器；静态测试不能替代编译与真机验收

## 1. 选型背景

Voyage 1.1.5 中文资源 `music_queue_*` 共 18 条（`strings.xml` 中独立于 R90 的 `music_queues_*` 21 条）。剩余候选中：

- `music_queue_*`（18 条）：既有 `MediaPlayerScreen` 内联 `QueueSheet`、`MediaPlaybackRepository` 队列读写与 `MusicQueuePrefetcher` 补链可复用，改动集中在本机队列面板与上限，不联网、不新增权限/Service/工具，选为本轮。
- `music_cache_*`（13 条）：`SimpleCache` 上限在初始化固定，动态调整需重建缓存实例，未编译条件下播放中崩溃风险高，未选。
- `music_reminder_*`（18 条）：需要定时提醒/通知权限或 Service，且本地无法静态验证到点触发，未选。
- `music_import_*`（16 条）：涉及在线平台歌单链接解析与联网验证，按约束不接入在线接口，未选。
- `music_background_*`（20 条）：主要是系统后台/电池优化/通知页跳转，真实系统行为无法静态验证，未选。
- `music_focus_*`（27 条）：需要改动音频焦点请求与回调，未编译条件下风险高，未选。
- `music_status_*`（25 条）：涉及第三方状态栏歌词服务与插件，无真实服务无法验证，未选。

## 2. 文件与改动

### 新增

- `app/src/main/java/com/toolbox/allinone/media/MusicQueuePanel.kt`（192 行，纯 Kotlin）：
  - `MusicQueueText`：18 条 `music_queue_*` 文案 + `limitReached(limit)` 模板（`%1\$d` / `Locale.ROOT`）+ 自有补充文案。
  - `QueueBucket`、`QueueEntry`、`QueueGroups`、`LimitedQueue`。
  - `MusicQueueRules`：上限选项 `[0, 50, 100, 200, 500]`、`normalizeLimit`、`appendCapacity`、`canSelectLimit`、`limitQueue`（保留当前曲窗口）、`matches`、`entries`（分组 + 查找）、`locateRow`、`clampPanelWidth`、`defaultPanelWidthDp`。
  - `MusicQueueFillStatus`：`StateFlow<Boolean>`，`reset` 与 `finish(attempted, resolvedAny)`。
- `app/src/main/java/com/toolbox/allinone/media/MusicQueuePanelSheet.kt`（691 行）：
  - `MusicQueueLimitStore`：`qf_music_queue_panel` 保存 `queue_limit` 与 `panel_width_dp`。
  - `favoriteQueueSongs`：写 `qf_media` 本机收藏标记并合并在线收藏。
  - `MusicQueuePanelSheet`：右侧 `Dialog` 侧栏（非平台默认宽度），遮罩点击关闭；左侧 18dp 分隔条拖动调宽并落盘；分组 + 搜索 + 定位当前；上限选择与提示；长按拖动排序、上下箭头、3 秒撤销移除；清空确认；全部收藏；存为自建歌单弹窗（默认名/空名/重名）；播放列表入口。
- `tools/test_round322_music_queue_panel.py`、`CHANGELOG_v2.6_R92.md`、本报告。
- 经验：`/home/user/.doubao/agent_mode/workspace/experience/qingfeng-toolbox-r92-music-queue-panel.md`。

### 修改

- `media/MediaPlayerScreen.kt`（4125 行）：`showQueue` 调用替换为 `MusicQueuePanelSheet`，删除旧 `QueueSheet` 内联实现（减少 207 行）。
- `data/media/MediaPlaybackRepository.kt`（1105 行）：`setQueue` 调用 `MusicQueueRules.limitQueue` 裁剪并 `MusicQueueFillStatus.reset()`；`appendQueue` 通过 `appendCapacity` 截断。
- `media/MusicQueuePrefetcher.kt`（141 行）：启动时重置补链状态；按 `appendCapacity` 规划批次；每次 append 前按最新剩余容量截断；记录 `attemptedAny` / `resolvedAny` 并 `finish`。
- `core/AppVersion.kt`：新增 R92 公告正文与置顶条目 `v2_6_music_queue_panel_r92_2026_12_25`。
- `ui/screens/OpenSourceScreen.kt`：置顶 R92 分组。
- `README.md`：当前版本标题改为 R92 持续增强，新增 R92 条目与 CHANGELOG 链接。

## 3. 18 条文案覆盖

`music_queue_clear` 清空队列、`music_queue_divider` 拖动调整队列宽度、`music_queue_empty` 播放队列为空、`music_queue_fill_failed` 歌单其余歌曲载入失败、`music_queue_filter` 在队列中查找、`music_queue_full` 播放队列已满、`music_queue_limit` 播放队列上限、`music_queue_limit_reached` 播放队列已达上限 `%1$d` 首、`music_queue_limit_unlimited` 不限、`music_queue_locate` 定位到当前播放、`music_queue_next` 接下来播放、`music_queue_now` 正在播放、`music_queue_others` 队列中的其他歌曲、`music_queue_played` 已播放、`music_queue_remove` 移出队列、`music_queue_reorder` 拖动排序、`music_queue_save` 全部收藏、`music_queue_save_playlist` 存为歌单。

- 模板占位符：Kotlin 字符串写 `%1\$d`，`String.format(Locale.ROOT, ...)` 输出原文。
- 自有补充文案：播放队列、没有匹配的歌曲、取消、关闭、收藏失败请重试、请输入歌单名称、已有同名歌单请修改名称、清空播放队列？、清空说明、空队列提示、已收藏 N 首；复用 R91 歌单名称/保存/已创建文案。

## 4. 行为规则

- 分组：当前有效时，`index < current` 为已播放，`index == current` 为正在播放，`index == current + 1` 为接下来播放，其后为队列中的其他歌曲；当前无效时全部归入其他歌曲。查找按标题/歌手/专辑忽略大小写包含匹配，展示项保留原始队列下标。
- 查找态：禁用长按拖拽与箭头排序，避免过滤后视觉相邻但队列下标不邻接；清空查找后恢复。移除仍按原 uri 延迟 3 秒，可点撤销。
- 上限裁剪：`limit == 0` 或队列未超限不裁剪；超限时若起始曲位置小于上限取队首窗口，否则取以起始曲结尾的窗口，并将起始下标调整到新窗口内，保证当前曲不丢；`appendCapacity` 限制追加上限；选择上限时不允许小于当前队列长度，并提示已达上限。
- 补链失败：仅在本次有候选歌曲、尝试过解析且整轮没有解析出任何链接时置失败；下一轮预取、`setQueue` 开始时重置；提示显示在队列面板。
- 侧栏宽度：范围为 `min(340dp, 屏宽-18dp)` 到 `屏宽-18dp`；默认 360dp；保存整数 dp；分隔条在左侧，拖动方向为向左增大宽度、向右减小。
- 全部收藏：不联网；本地/直链写 `fav_<uri.hashCode()>`；能通过 `MusicApiClient.songIdForUrl` 反查 ID 的追加到在线收藏列表；不删除既有收藏。
- 存为歌单：调用 `LocalPlaylistRepository.create(name, songs = queue.map { it.uri })`，默认名称由 `MusicPlaylistRules.defaultName` 生成；空名/重名在弹窗内提示，保存后显示 R91 已创建提示。

## 5. 非目标与限制

- 未新增工具（125 项）、未新增依赖/权限/Service/资产；未修改 Manifest、Gradle、路由、Room schema、`MusicQueueStore` 键名。
- 未改 R90 多播放列表模型与存储；队列面板底部仍进入 R90 播放列表面板。
- 不改在线取链逻辑与音源策略；补链失败仅提示，不重试、不切换音源。
- 队列上限仅本机偏好，不跨设备同步；播放中降低上限至当前队列长度以下被拦截并提示。
- 侧栏为 `Dialog` 覆盖层而非持久分栏，窄屏下几乎占满宽度（屏宽-18dp 上限），横屏/平板可明显看到宽度调整。
- 未复制 APK 代码或资源；未运行 Gradle 编译/单测/打包、未真机安装、未使用平台浏览器。

## 6. 静态验证计划与结果

- `tools/test_round322_music_queue_panel.py`：18 条中文逐字、Python 镜像纯函数（分组/查找/上限/宽度/补链状态）、源码契约、文档/公告/开源/README/版本/工具数/Manifest/Gradle、括号配平、四节点。
- 回归：`test_round321_music_playlists.py`、`test_round320_music_queues.py`、`test_round319_music_sleep.py`、`test_round318_music_report.py`。
- 长程：`lh validate`、`长任务门禁.py --can-stop --json`、`校验索引.py`、清理 `.tmp`、仅提交 `.long-horizon/`。
- 最终结果：以上静态命令全部通过；未运行 Gradle 编译/单测/打包与真机验证。

## 7. 风险

- Compose 侧栏 `Dialog`、`OutlinedTextField`、拖拽手势仅静态核对，未编译；1.1 文件/依赖版本下的 API 兼容性需编译验证。
- `MediaPlaybackRepository.setQueue` 在非主线程调用时 `MusicQueueLimitStore.load` 读取 SharedPreferences（已有类似读偏好调用，风险低）；上线前需真机确认首播与后台补链上限裁剪行为。
- 队列歌单取链存在单次失败即提示的可能（整轮无成功解析）；若用户网络波动，提示用于告知未补齐而非错误断言。