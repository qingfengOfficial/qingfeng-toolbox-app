---
id: "task-20261225-r98status"
type: "task"
created: "2026-12-25T23:40:00"
updated: "2026-12-25T23:40:00"
status: "active"
edges:
  - target: "decision-20261225-e98a01"
    relation: "implements"
  - target: "milestone-20261225-h98d04"
    relation: "leads_to"
  - target: "context-20261224-qfroot"
    relation: "related"
tags: ["R98", "Voyage", "未编译"]
weight: 0.9
---

# R98 Voyage 1.1.5 状态栏歌词（常驻通知歌词 / 逐字与制作信息过滤 / SuperLyric 探测）
## Content
- 依据 Voyage 1.1.5 `music_status_*`（25 条）落地纯模型 `media/MusicStatus.kt`：25 条逐字（含 `LYRICS_CONNECTED=已连接，接口版本 %1\$d`、`music_status_lyrics_reset_confirm`、7 条播放状态错误）；`MusicStatusErrorKind` + `errorText` 映射；`MusicStatusSettings` 九项；`MusicStatusRules` 实现清洗（偏移 ±40dp/步进 4）、`isCreditLine`、`displayLineIndex`（隐藏制作行时向前找非制作行）、`displayLineText`（有 `LyricWord.startMs` 时拼已唱前缀，否则整行）、`statusBarText`（开关/投放/偏移 `positionMs-offsetMs`/歌名回退）、`notificationTitle`（专辑可选）、`offsetLabel`。
- 新增 `media/MusicStatusStore.kt`：`qf_music_status` 9 键本机持久化与恢复默认。
- 新增 `media/MusicStatusController.kt`：`probeSuperLyric(context)` 反射 `android.os.ServiceManager.getService("super_lyric.v4" / "super_lyric")` + 包名 `com.hchen.superlyric` 探测，输出 `CONNECTED(4)/OUTDATED/MISSING/UNSUPPORTED`，不绑定不发布；`applySettings`/`resetSettings` 保存并立即刷新通知；`MusicStatusLyricRuntime` 按 URL 反查歌曲 ID，读 `MusicLyricsCache` 或 `lyricDetailedAny` 并 `parseMerged`；`MusicStatusNotifier` 独立常驻通知通道 `music_status_lyric` / ID 1002，`lastSignature` 去重，`isShowing` 反映显示状态。
- 新增 `media/MusicStatusSheet.kt`：SuperLyric 状态卡与重新检测、内容 7 开关、偏移步进、恢复默认确认、正在显示、关闭；接线 `MediaPlaybackRepository.publish()`（500ms tick 刷新 + 切歌加载歌词）、`MediaPlayerScreen` 歌词页同步未偏移歌词、`MusicMineScreen` 入口。
- 文档与验证：`tools/test_round328_music_status.py`、`CHANGELOG_v2.6_R98.md`、`reports/ROUND328_R98_VOYAGE_MUSIC_STATUS_20261225.md`、README、`AppVersion` 公告（`v2_6_music_status_lyrics_r98_2026_12_25`）、`OpenSourceScreen` R98 分组、经验 `qingfeng-toolbox-r98-music-status.md`；边界：状态栏偏移只保存回显、投放开关无检测、逐字按 500ms tick 前缀、7 条错误文案仅映射不改旧链路；无新增依赖/权限/Service/资产，工具 125、版本 2.6/26，未运行 Gradle。

## Context
用户持续「继续下一步开发」推进 Voyage 1.1.5 移植；本轮按用户已确认的音乐四组全部推进。

## Backlinks
- context-20261224-qfroot → related
- decision-20261225-e98a01 → implements
- milestone-20261225-h98d04 → leads_to
