---
id: "task-20261224-r81lyricio"
type: "task"
created: "2026-12-24T23:10:00"
updated: "2026-12-24T23:50:00"
status: "active"
edges:
  - target: "decision-20261224-e81a01"
    relation: "implements"
  - target: "milestone-20261224-h81d04"
    relation: "leads_to"
  - target: "context-20261224-qfroot"
    relation: "related"
tags: ["R81","Voyage","歌词导出","歌词导入","LRC","SAF","未编译"]
weight: 0.9
---

# R81 Voyage 1.1.5 歌词导出 / 导入校验

## Content
- 依据 Voyage 1.1.5 新增中文串 `music_lyrics_export` / `music_lyrics_export_empty` / `music_lyrics_exported` / `music_lyrics_import_empty`，补齐清风播放页与歌词工坊的歌词文件闭环。
- 新增 `media/LyricTransfer.kt`（93 行）：`buildLrc` 把 `LyricLine` 按 `[mm:ss.xx]` 导出为 LRC；`parseImport` 复用 `LyricCodec.decodeBytes` + `LyricParser.parseAny` 校验；`readImport`/`writeExport` 在 IO 线程做 SAF 读写；`suggestedFileName` 清理非法字符并回退 `lyrics.lrc`；集中 5 个交互文案常量。
- 播放页 `MediaPlayerScreen.kt`：歌词页新增「导出歌词」（有歌词行与空态各一入口），`CreateDocument("text/plain")` 保存 `.lrc`；`lyricPicker` 导入先校验，无法识别提示 `IMPORT_EMPTY` 且不覆盖旧绑定，成功提示 `IMPORTED`。
- 歌词工坊 `LyricsStudioScreen.kt`：新增「导入歌词 / 导出歌词」SAF 按钮、导入后自动解析预览、错误/成功提示条；`parse(text)` 参数化。
- 文档：`CHANGELOG_v2.6_R81.md`、`reports/ROUND311_R81_VOYAGE_LYRICS_TRANSFER_20261224.md`、`README.md`、`AppVersion.kt` R81 公告置顶、`OpenSourceScreen.kt` R81 参考分组、经验文件与长程图谱。
- 约束：未新增依赖/工具（工具中心仍 124），版本仍 2.6 / 26；未运行 Gradle 编译/打包/真机，未使用平台浏览器。

## Context
R80 已交付 Voyage 1.1.5 剩余生活在线功能；用户要求“继续下一步开发”，R81 选择 1.1.5 差异中无需外部数据/权限的歌词导出与导入校验。

## Backlinks
- context-20261224-qfroot → related
- milestone-20261224-h81d04 → related
- decision-20261224-e81a01 → implements