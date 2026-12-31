# 清风工具箱 v2.6 — R92 播放队列面板（查找 / 分组 / 上限 / 收藏存歌单）

- 日期：2026-12-25
- 版本：2.6 / versionCode 26（不变）
- 工具中心：125 项（不变）
- 类型：参考 Voyage 1.1.5 `music_queue_*` 18 条中文文案语义，自有 Kotlin/Compose 实现；未复制 APK 代码或资源
- 验证状态：未编译 / 未打包（未运行 Gradle 编译 / 单测），未真机安装，未使用平台浏览器；仅静态测试与回归

## 新增文件

- `app/src/main/java/com/toolbox/allinone/media/MusicQueuePanel.kt`（192 行，纯 Kotlin，仅 `java.util.Locale` 与 `kotlinx.coroutines.flow`）：
  - `MusicQueueText`：`music_queue_*` 18 条中文文案（含 `limitReached(limit)` 模板，Kotlin 写 `%1\$d`）；补充侧栏自有文案。
  - `QueueBucket`（PLAYED / NOW / NEXT / OTHERS）、`QueueEntry`、`QueueGroups`、`LimitedQueue`。
  - `MusicQueueRules`：可选上限 `0/50/100/200/500`、`normalizeLimit`、`appendCapacity`、`canSelectLimit`、`limitQueue`（保留当前起始曲的窗口裁剪）、`matches`、`entries`（分组 + 查找）、`locateRow`、`clampPanelWidth`、`defaultPanelWidthDp`。
  - `MusicQueueFillStatus`：`reset` / `finish(attempted, resolvedAny)`，仅在仍有候选歌曲但整轮未解析出任何链接时置失败。
- `app/src/main/java/com/toolbox/allinone/media/MusicQueuePanelSheet.kt`（691 行）：
  - `MusicQueueLimitStore`：本机 `qf_music_queue_panel` 保存队列上限与侧栏宽度。
  - `favoriteQueueSongs`：本地/直链写入 `qf_media` 本机收藏标记，能反查在线歌曲 ID 的条目同步写入在线收藏列表；仅本机读写，不发起网络请求。
  - `MusicQueuePanelSheet`：右侧可调宽侧栏（左侧 18dp 分隔条左右拖动，宽度按屏幕钳制并记住）；标题/关闭、清空队列（二次确认）、定位到当前播放、队列内查找、队列上限选择与达到上限提示、分组列表、长按拖动排序与上下箭头微调、3 秒撤销移除、全部收藏、存为自建歌单（默认名「歌单 N」、空名/重名提示）、播放列表入口。

## 修改文件

- `app/src/main/java/com/toolbox/allinone/media/MediaPlayerScreen.kt`（4125 行）：队列面板调用改为 `MusicQueuePanelSheet`，删除旧内联 `QueueSheet`。
- `app/src/main/java/com/toolbox/allinone/data/media/MediaPlaybackRepository.kt`（1105 行）：`setQueue` 按本机上限裁剪并保留当前起始曲、重置补链失败状态；`appendQueue` 按剩余容量截断追加。
- `app/src/main/java/com/toolbox/allinone/media/MusicQueuePrefetcher.kt`（141 行）：按队列上限规划与截断补链批次；记录本轮是否尝试/是否解析到链接，结束后更新 `MusicQueueFillStatus`。
- `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt`：新增 `ANNOUNCEMENT_BODY_2026_12_25_R92` 与置顶公告 `v2_6_music_queue_panel_r92_2026_12_25`。
- `app/src/main/java/com/toolbox/allinone/ui/screens/OpenSourceScreen.kt`：置顶 R92 开源参考分组。
- `README.md`：当前版本标题改为 R92 持续增强，新增 R92 条目与文档链接。

## 文案映射（Voyage 1.1.5 `music_queue_*`，18 条）

| 键 | 中文 | 使用位置 |
| --- | --- | --- |
| `music_queue_clear` | 清空队列 | 侧栏按钮与清空确认主按钮 |
| `music_queue_divider` | 拖动调整队列宽度 | 左侧分隔条语义描述 |
| `music_queue_empty` | 播放队列为空 | 队列空态标题与计数行 |
| `music_queue_fill_failed` | 歌单其余歌曲载入失败 | 补链状态提示 |
| `music_queue_filter` | 在队列中查找 | 搜索框占位 |
| `music_queue_full` | 播放队列已满 | 达到上限时的计数行标记 |
| `music_queue_limit` | 播放队列上限 | 上限选择区标题 |
| `music_queue_limit_reached` | 播放队列已达上限 %1$d 首 | 达到上限说明与选择过小上限提示 |
| `music_queue_limit_unlimited` | 不限 | 上限 0 选项 |
| `music_queue_locate` | 定位到当前播放 | 定位按钮，清空查找并滚动到当前曲 |
| `music_queue_next` | 接下来播放 | 紧邻当前曲的下一首分组标题 |
| `music_queue_now` | 正在播放 | 当前曲分组标题 |
| `music_queue_others` | 队列中的其他歌曲 | 后续其余歌曲/无有效当前曲分组标题 |
| `music_queue_played` | 已播放 | 当前曲之前的歌曲分组标题 |
| `music_queue_remove` | 移出队列 | 移除图标语义 |
| `music_queue_reorder` | 拖动排序 | 拖动手柄语义 |
| `music_queue_save` | 全部收藏 | 侧栏底部按钮 |
| `music_queue_save_playlist` | 存为歌单 | 侧栏底部按钮与弹窗标题 |

模板占位符在 Kotlin 中写 `%1\$d`，通过 `String.format(Locale.ROOT, ...)` 输出与原文一致。

## 行为与边界

- 上限：新建队列超限时切出包含起始曲的窗口；追加/后台补链只保留剩余容量；播放中不允许把上限调到小于当前队列长度（提示已达上限），避免静默裁掉正在播放的队列。
- 搜索与排序：查找状态下仅展示命中条目并禁用拖拽/箭头排序（避免分组下标歧义）；清空查找后可用长按拖动或上下箭头微调；移出仍延迟 3 秒并可撤销。
- 分组：已播放为当前曲之前，正在播放为当前曲，接下来播放为紧邻下一首，队列中的其他歌曲为其后剩余曲目；无有效当前曲时全部归入其他歌曲。
- 收藏与存歌单：全部收藏只写本机偏好与已有本地/在线收藏模型，不联网；存歌单调用本地歌单仓库并检查空名/重名，不新增存储键。
- 侧栏宽度：保存整数 dp 到本机偏好；宽度限制为 `min(340dp, 屏宽-18dp)` 到 `屏宽-18dp`，留出 18dp 拖动手柄。
- 未新增工具（125 项）、未新增依赖/权限/Service/资产，未修改 Manifest / Gradle / 路由 / Room schema；版本保持 2.6 / 26；未复制 APK 内代码或资源。

## 静态验证

- `tools/test_round322_music_queue_panel.py`：18 条文案逐字、Python 镜像分组/查找/上限裁剪/宽度限制/补链失败、源码契约、公告/开源/README/版本/工具数/Manifest/Gradle、括号配平与长程节点检查。
- 回归：`test_round321_music_playlists.py`、`test_round320_music_queues.py`、`test_round319_music_sleep.py`、`test_round318_music_report.py`。
- 长程：`lh validate`、`长任务门禁.py --can-stop --json`、`校验索引.py`；详见 `reports/ROUND322_R92_VOYAGE_MUSIC_QUEUE_PANEL_20261225.md`。