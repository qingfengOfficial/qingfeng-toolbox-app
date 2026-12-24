---
id: "task-20261225-r87lyrics"
type: "task"
created: "2026-12-25T00:44:00"
updated: "2026-12-25T00:44:00"
status: "active"
edges:
  - target: "decision-20261225-e87a01"
    relation: "implements"
  - target: "milestone-20261225-h87d04"
    relation: "leads_to"
  - target: "context-20261224-qfroot"
    relation: "related"
tags: ["R87", "Voyage", "歌词偏移", "持久化", "音乐", "Compose", "未编译"]
weight: 0.9
---

# R87 Voyage 1.1.5 歌词偏移持久化（单曲 + 全局）

## Content
- 依据 Voyage 1.1.5 中文资源 `music_lyrics_offset_*`（第 7151–7160 行，共 10 条）字符串语义，把清风播放页歌词页原本仅本次播放的内存态偏移升级为本机 SharedPreferences 持久化：`globalMs` 全部歌曲偏移 + `trackOffsets` 单曲偏移叠加生效，限制 ±10 秒。
- 新增 `media/LyricsOffsetStore.kt`（177 行）：`LyricsOffsetText` 逐字对齐 Voyage 10 条中文串/模板（保留 `%1$s` / `%1$d`）；`LyricsOffsetSettings(globalMs, trackOffsets)` 与 `sanitized()`（±10 秒、去 0、键 trim 截 512、最多 500 首）；`effectiveOffset`；`withGlobal/adjustGlobal/withTrack/adjustTrack/clearTrack/clearAllTracks`；`lyricsTrackKey`（本地 content/file 用 URI、在线用归一化 歌名|歌手、空标题回退 URI/unknown）；`formatLyricsOffsetSeconds/Signed/Label` 与 `formatLyricsOffsetTracksCount`；`LyricsOffsetStore`（`qf_lyrics_offset_v1` / `offsets_json`，`org.json` 编解码，损坏 JSON 回退默认，save 前清洗）。
- 修改 `media/MediaPlayerScreen.kt`：`LyricsPage` 移除 `var lyricOffsetMs by rememberSaveable(audioUri) { mutableIntStateOf(0) }`，改为加载持久化 `LyricsOffsetStore.load(context)` + `trackKey` + `effectiveOffset`；所有快捷 `-0.2s/+0.2s/归零`（只清单曲）经 `persistOffsetSettings` 保存；新增摘要行（单曲偏移/全部歌曲偏移 + 偏移设置）与 `LyricsOffsetSettingsDialog` / `LyricsOffsetAdjustBlock`（全局/单曲调整、已调整 N 首、本曲生效偏移、清除全部单曲偏移二次确认，只清单曲保留全局）；`displayedLyrics` 仍以有效 `lyricOffsetMs` 为 key，`onInfo` 回传有效偏移同步外层设置面板。
- 文档与验证：`tools/test_round317_lyrics_offset.py`（440 行）静态契约 + Voyage 文案逐字 + Python 镜像；更新 R86 测试 README 标题断言为 R86+ 正则；`CHANGELOG_v2.6_R87.md`、`reports/ROUND317_R87_VOYAGE_LYRICS_OFFSET_20261225.md`、README、AppVersion R87 公告、OpenSourceScreen R87 分组、经验文件；未新增工具（仍 125）、未新增依赖/权限/Service/资产，版本仍 2.6 / 26；未运行 Gradle/未真机/未使用平台浏览器。

## Context
用户持续要求「继续下一步开发」推进 Voyage 最新版功能移植；R87 在 `xiangqi_*`（需新工具且触发旧工具数断言）、`music_mix_*`（真实混音风险高）与 `music_lyrics_offset_*`（范围清晰、纯本地、无需新增工具）之间选择歌词偏移持久化。

## Backlinks
- context-20261224-qfroot → related
- decision-20261225-e87a01 → implements
- milestone-20261225-h87d04 → related
