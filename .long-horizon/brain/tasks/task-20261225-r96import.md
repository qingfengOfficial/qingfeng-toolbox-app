---
id: "task-20261225-r96import"
type: "task"
created: "2026-12-25T23:40:00"
updated: "2026-12-25T23:40:00"
status: "active"
edges:
  - target: "decision-20261225-e96a01"
    relation: "implements"
  - target: "milestone-20261225-h96d04"
    relation: "leads_to"
  - target: "context-20261224-qfroot"
    relation: "related"
tags: ["R96", "Voyage", "未编译"]
weight: 0.9
---

# R96 Voyage 1.1.5 导入歌单（分享链接识别 / 跨平台编号 / 打开与更新）
## Content
- 依据 Voyage 1.1.5 `music_import_*`（16 条）落地纯模型 `media/MusicImport.kt`：文案逐字（含 `ERROR_KUGOU=暂不支持此类溪语歌单链接，请使用歌单编号`、`PROGRESS=已获取 %1$d / %2$d 首`）；`MusicImportPlatform` 六平台；`MusicImportRules` 实现 `extractUrl`（去尾部中英文标点）、`hostOf`、`detectPlatform`、`queryParam`（`? / & / #`）、各平台歌单 ID 提取、`parse`（自动识别/手动平台/纯编号/未知域名/酷狗专用错误/平台不匹配错误）。
- 新增 `media/MusicImportRepository.kt`：`MusicImportStore` 存 `qf_music_imports` 的 `playlists` JSON 数组（最多 30 个歌单 × 500 首，同键覆盖并置顶）；`fetch` 网易云走 `MusicApiClient.playlistDetailPageAny(id, 200)`，其它平台复用 `MusicAccountRepository.session/playlists/tracks`，失败统一 `ERROR_PLAYLIST`；`resolvePlayable` 先 `rememberAccountTrack`，再 `searchAny(query, 8)` 做归一化标题+歌手匹配。
- 新增 `media/MusicImportSheet.kt`：平台 `FilterChip`、输入框 + 剪贴板粘贴、识别/进度/错误、结果卡（导入/更新/打开）、已导入列表、详情 `LazyColumn` 点曲播放（`MusicPlaybackController.startSong` + `MediaPlayerRoute.create`）、导入其他歌单/删除/关闭；组合 lambda 提前返回改为 if/else。接线 `PlaylistScreen`（我的歌单「导入歌单」）与 `MusicMineScreen`（「你的音乐」入口）。
- 文档与验证：`tools/test_round326_music_import.py`（16 条逐字 + 12 个解析镜像用例 + 源码/接线/文档/括号）、`CHANGELOG_v2.6_R96.md`、`reports/ROUND326_R96_VOYAGE_MUSIC_IMPORT_20261225.md`、README、`AppVersion` 公告（`v2_6_music_import_r96_2026_12_25`）、`OpenSourceScreen` R96 分组、经验 `qingfeng-toolbox-r96-music-import.md`；无新增依赖/权限/Service/资产，工具 125、版本 2.6/26，未运行 Gradle。

## Context
用户持续「继续下一步开发」推进 Voyage 1.1.5 移植；本轮按用户已确认的音乐四组全部推进。

## Backlinks
- context-20261224-qfroot → related
- decision-20261225-e96a01 → implements
- milestone-20261225-h96d04 → leads_to
