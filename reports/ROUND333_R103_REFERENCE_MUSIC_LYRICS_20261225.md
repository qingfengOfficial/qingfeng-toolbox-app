# ROUND333 · R103 参考 Voyage 1.1.5 music_lyrics_*（69 条）歌词样式与操作

## 目标
- 对齐 1.1.5 `music_lyrics_*` 69 条中文文案，落地歌词样式设置、渲染接线、复制/导出/导入与自定义字体。

## 落地
- 新增 `MusicLyricsText.kt`（69 条，含 `TITLE = "歌词"`）、`MusicLyrics.kt`（`MusicLyricsStyle`/`MusicLyricsRules`/`MusicLyricsStore`/`MusicLyricsFontStore`）、`MusicLyricsSheet.kt`。
- `MediaPlayerScreen.kt` 的 `LyricsPage`/`KaraokeWipeText` 接入字号、字重、行高、字距、当前行位置、颜色与发光、景深模糊、边缘淡出、翻译/音译/和声字号、滚动时长、简洁歌词页、跨平台逐字歌词开关、复制、导出、导入（TXT/LRC）、自定义字体导入/删除与偏移入口。
- 公告 `v2_6_music_lyrics_r103_2026_12_25`、OpenSource R103 分组、README、CHANGELOG `CHANGELOG_v2.6_R103.md`。

## 边界 / 未做
- 和声字号只保存/回显；跨平台逐字歌词开关禁用且不请求其他平台；滚动时长用于当前行淡入/缩放与 0 值直接定位选择，列表平滑滚动沿用系统默认时长。
- 自定义字体复制到应用私有 `lyrics-fonts` 目录（≤ 8MB）并用 `Typeface.createFromFile` 校验，不申请存储权限。
- 不新增工具（仍 125 项）、依赖、权限、Service、资产；未复制 APK 代码/资源；未接参考在线接口；版本 2.6 / 26。
- **未运行 Gradle 编译/测试/打包**，静态测试 `tools/test_round333_music_lyrics.py` 通过，不能替代编译与真机验收。

## 静态验证
`python3 tools/test_round333_music_lyrics.py`：文案 69 条全覆盖、样式/字体规则与渲染接线、公告/文档、括号配平通过。