# 清风工具箱 v2.6 · R103 变更记录（2026-12-25）

## 主题：参考 Voyage 1.1.5 `music_lyrics_*`（69 条）落地「歌词样式与操作」

### 新增
- `media/MusicLyricsText.kt`：69 条 `music_lyrics_*` 中文文案常量（含无下划线的 `music_lyrics = 歌词` 标题）。
- `media/MusicLyrics.kt`
  - `MusicLyricsWeight`（常规/中等/粗体/特粗）、`MusicLyricsColorSource`（白色/封面取色/自定义）、`MusicLyricsFont`（系统/等宽/衬线/自定义）、`MusicLyricsStyle` 模型。
  - `MusicLyricsRules`：`qf_music_lyrics_style` 存储键、字号 14–40、行高 100–200%、字距 -1–4、当前行位置 0–4、景深模糊 0–24、翻译字号 10–24、音译字号 9–20、和声字号 9–24、滚动时长 0–600ms、6 个自定义 ARGB 颜色、样式摘要、当前行/非当前行字号、行高（sp）及 `resolveTypeface`。
  - `MusicLyricsStore`：样式 JSON 读写。
  - `LyricsFontImportResult` / `MusicLyricsFontStore`：导入字体复制到应用私有 `lyrics-fonts` 目录（单文件 ≤ 8MB），用 `Typeface.createFromFile` 校验，支持删除与解析；不申请存储权限。
- `media/MusicLyricsSheet.kt`：歌词样式设置面板（字号、字重、行高、字距、当前行位置、颜色与发光、景深模糊、边缘淡出、翻译/音译/和声字号、滚动时长、简洁歌词页、跨平台逐字歌词开关、自定义字体导入/删除、重置等）。

### 接线
- `media/MediaPlayerScreen.kt`：`LyricsPage` 接入 `MusicLyricsSheet` 与全部样式参数；`KaraokeWipeText` 支持 `fontFamily`、`lineHeight`、`letterSpacing`、`shadow`；新增复制歌词、导出、导入（TXT/LRC）、自定义字体导入/删除、歌词偏移入口；调用处传入 `onTogglePlay`。

### 边界与未做
- 和声字号只保存与回显；当前歌词模型没有单独标记和声行，不参与逐行渲染。
- 跨平台逐字歌词开关在面板中禁用并明确提示当前版本不会请求其他平台。
- 滚动动画时长用于当前行淡入/缩放与 `0` 值直接定位/正数平滑滚动的选择；列表平滑滚动沿用系统默认时长。
- 自定义字体导入只复制到应用私有目录并用 `Typeface.createFromFile` 校验，不新增存储权限。
- 不新增工具（工具中心仍 125 项）、依赖、权限、Service、资产；未复制 APK 代码或资源，未接入参考在线接口；版本仍为 2.6 / versionCode 26。
- 本轮**未运行 Gradle 编译 / 测试 / 打包**，静态核对（`tools/test_round333_music_lyrics.py`）不能替代编译与真机验收。