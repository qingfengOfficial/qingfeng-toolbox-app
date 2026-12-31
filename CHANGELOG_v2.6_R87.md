# 清风工具箱 v2.6 · R87 变更记录（Voyage 1.1.5 歌词偏移持久化 · 单曲 + 全局）

日期：2026-12-25
版本：`versionName = "2.6"`、`versionCode = 26`（保持不变）
范围：参考官方最新 **Voyage 1.1.5** 的 `music_lyrics_offset_*` 中文字符串语义，把清风播放页歌词页原本仅本次播放内存态的歌词偏移升级为**本机持久化**：支持「全部歌曲偏移」+「单曲偏移」叠加、快捷 ±0.2s 调整、偏移设置弹窗、「已调整 N 首」与「清除全部单曲偏移？」二次确认；完全本地、不联网。

> 重要：按用户长期约束，**本轮未运行 Gradle / compile / test / assemble / 打包 / 构建**，未进行真机安装，也未使用平台浏览器。以下为源码、交互接线与文档交付；静态核对与 Python 镜像不能替代编译和真机验收。

## 一、背景与依据

- 事实：`/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml` 第 7151–7160 行含完整的 `music_lyrics_offset_*` 中文串：
  - `music_lyrics_offset_clear_confirm` = 清除全部单曲偏移？
  - `music_lyrics_offset_earlier` = 歌词提前
  - `music_lyrics_offset_earlier_value` = 提前 %1$s 秒
  - `music_lyrics_offset_global` = 全部歌曲偏移
  - `music_lyrics_offset_later` = 歌词延后
  - `music_lyrics_offset_later_value` = 延后 %1$s 秒
  - `music_lyrics_offset_none` = 未调整
  - `music_lyrics_offset_track` = 调整歌词时间
  - `music_lyrics_offset_tracks` = 单曲偏移
  - `music_lyrics_offset_tracks_count` = 已调整 %1$d 首
- 事实：清风 `media/MediaPlayerScreen.kt` 的 `LyricsPage` 此前只有 `var lyricOffsetMs by rememberSaveable(audioUri) { mutableIntStateOf(0) }`，偏移仅存在于当前页面内存，退出歌词页/切换歌曲/重启后不保留，也没有全局偏移和单曲管理。
- 【决策】R87 选「歌词偏移持久化」落地：
  - 新增 `media/LyricsOffsetStore.kt` 公共层（纯本地 SharedPreferences + `org.json`，无网络调用）；
  - 以「全部歌曲偏移 + 单曲偏移」两层叠加，`effectiveOffset = clamp(global + track, ±10s)`；
  - 单曲键：本地 `content://` / `file://` 曲目用 URI（文件稳定、不依赖晚到元数据）；在线曲目优先用归一化「歌名 + 歌手」，同一首歌跨音源共享单曲偏移；标题为空回退 URI，再回退 `unknown`；
  - 播放页歌词页保留 `-0.2s / +0.2s / 归零` 快捷按钮，新增摘要行与「偏移设置」弹窗、`已调整 N 首`、`清除全部单曲偏移？` 二次确认（只清单曲、保留全局）；
  - 不新增工具（工具中心仍 125 项），不新增依赖/权限/Service/资产，版本号保持 2.6 / 26。

## 二、实现内容

### 1. 新增 `media/LyricsOffsetStore.kt`（177 行）

| 能力 | 实现 |
|---|---|
| 文案常量 | `LyricsOffsetText` 定义与 Voyage 1.1.5 `music_lyrics_offset_*` 逐字对应的 10 条中文串/模板（`%1$s`、`%1$d` 原样保留，`String.format(Locale.ROOT, ...)` 格式化）；另定义自有 UI 串（偏移设置 / 归零 / 清除全部单曲偏移 / 清除 / 取消 / 完成 / 说明） |
| 数据模型 | `LyricsOffsetSettings(globalMs: Int = 0, trackOffsets: Map<String, Int> = emptyMap())`；`trackOffset(key)`、`effectiveOffset(key)`、`adjustedTrackCount` |
| 边界与清洗 | `MAX_OFFSET_MS = 10_000`（±10 秒）、`STEP_MS = 200`、`MAX_TRACKS = 500`、`MAX_KEY_LENGTH = 512`；`sanitized()` 全局/单曲夹紧 ±10 秒、键 trim 截 512、去空键、丢弃 0 偏移、单曲最多 500 条 |
| 调整 API | `withGlobal(ms)`、`adjustGlobal(deltaMs)`、`withTrack(key, ms)`、`adjustTrack(key, deltaMs)`（先 trim/截断 key 再叠加并夹紧）、`clearTrack(key)`、`clearAllTracks()`（保留全局） |
| 单曲键 | `lyricsTrackKey(uri, title, artist)`：`content://` / `file://` → `uri:<rawUri>`；在线标题非空 → `song:<title.lowercase>|<artist.lowercase>`；标题空 → `uri:<rawUri>`；全空 → `unknown` |
| 格式化 | `formatLyricsOffsetSeconds`（一位小数）、`formatLyricsOffsetSigned`（`+0.2s` / `-0.2s` / `0.0s`）、`formatLyricsOffsetLabel`（0 → 未调整，正 → 延后 X 秒，负 → 提前 X 秒）、`formatLyricsOffsetTracksCount`（已调整 N 首） |
| 存储 | `LyricsOffsetStore`：SharedPreferences `qf_lyrics_offset_v1` / key `offsets_json`；`encode` 写 `globalMs` 与 `trackOffsets` 对象；`decode` 读回后统一 `sanitized()`；`load` 损坏 JSON 用 `runCatching { decode(raw) }.getOrDefault(LyricsOffsetSettings())` 回退默认；`save` 写入前 `sanitize` |

离线核对：`LyricsOffsetStore.kt` 无 `java.net` / `HttpURLConnection` / `okhttp` / `URL(` / `http://` / `https://` / Retrofit 等网络调用，仅依赖 `android.content.Context`、`org.json.JSONObject` 与 `java.util.Locale`。

### 2. 修改 `media/MediaPlayerScreen.kt`（`LyricsPage` 与偏移弹窗）

- 状态：移除 `var lyricOffsetMs by rememberSaveable(audioUri) { mutableIntStateOf(0) }`；改为：
  - `val trackKey = remember(audioUri, state.title, state.artist) { lyricsTrackKey(audioUri.toString(), state.title, state.artist) }`；
  - `var offsetSettings by remember { mutableStateOf(LyricsOffsetStore.load(context)) }`；
  - `val trackOffsetMs = offsetSettings.trackOffset(trackKey)`、`val globalOffsetMs = ...`、`val lyricOffsetMs = offsetSettings.effectiveOffset(trackKey)`；
  - `fun persistOffsetSettings(next)` 统一 `sanitized()` 后更新状态并 `LyricsOffsetStore.save(context, safe)`；
  - `LaunchedEffect(lyricInfo, lyricOffsetMs) { onInfo(lyricInfo.copy(offsetMs = lyricOffsetMs)) }`，外层设置面板「时间偏移」仍实时同步有效偏移。
- 逐字渲染：`displayedLyrics = remember(lyrics, lyricOffsetMs)` 逻辑不变，仍把 `timeMs`、`words.startMs`、`romanizationWords.startMs` 加 `shift` 并 `coerceAtLeast(0L)`；差异是 `lyricOffsetMs` 现在来自持久化设置的全局 + 单曲叠加。
- 歌词页快捷行：「歌词偏移」+ `-0.2s` + 有效偏移 + `+0.2s` + 单曲非 0 时的「归零」（只清本曲）；下方摘要行显示「单曲偏移 {提前/延后/未调整} · 全部歌曲偏移 {…}」与「偏移设置」按钮。
- 新增 `LyricsOffsetSettingsDialog`（AlertDialog，标题「调整歌词时间」）：
  - 说明：`STEP_HINT`「正值让歌词延后，负值让歌词提前；单曲偏移会叠加在全部歌曲偏移上。」
  - `LyricsOffsetAdjustBlock` 两行：「全部歌曲偏移」与「单曲偏移」，各自显示格式化值、`-0.2s` / `+0.2s` / 非 0 时可「归零」；
  - 显示「单曲偏移 · 已调整 N 首」与「本曲生效偏移：{…}」；
  - 「清除全部单曲偏移」按钮（无单曲偏移时 disabled）触发第二个 AlertDialog：「清除全部单曲偏移？」+ 说明「仅清除全部单曲偏移，全部歌曲偏移会保留。」，确认才调用 `clearAllTracks()`；取消/点外部关闭不修改。
- 复用现有组件：`AlertDialog`、`TextButton`（项目 `QfTextButton` 别名）、`MaterialTheme` 颜色；未新增依赖/图标库。

### 3. 测试与文档接线

- 新增 `tools/test_round317_lyrics_offset.py`（440 行）：Voyage 10 条 `music_lyrics_offset_*` 逐字对照；`LyricsOffsetStore.kt` 离线与边界契约；`MediaPlayerScreen.kt` 持久化接线与旧内存状态移除；Python 镜像测试单曲键（本地/在线/同歌跨源/空标题）、清洗夹紧/500 上限/512 键截断、叠加夹紧、调整与清除、文案格式化、JSON 往返与损坏回退；公告/开源分组/README/工具数 125/版本 2.6/26；括号配平；长程节点。
- 更新 `tools/test_round316_music_daily_picks.py` 一行：R86 当时把 README 当前版本标题硬编码为 `R86 持续增强`，R87 更新为 `R87 持续增强` 后旧断言会误报；改为正则允许 `R86` 及以上（`R(8[6-9]|9\d+)`）且仍要求 `v2.6 / versionCode 26`，语义是「版本不升、R86 条目保留」，R86 其余断言不动。
- `core/AppVersion.kt`：新增并置顶 R87 公告（id `v2_6_lyrics_offset_r87_2026_12_25`，标题「2.6 增强：歌词偏移持久化（单曲 + 全局）」），声明未新增工具 125 / 未新增依赖权限 / 未编译。
- `ui/screens/OpenSourceScreen.kt`：置顶 R87 分组「R87 Voyage 1.1.5 歌词偏移持久化」，声明仅参考字符串语义、自有实现、不联网。
- `README.md`：当前版本标题改 R87，新增 R87 增强说明与详细变更索引。

## 三、修改与新增文件

| 文件 | 变更 |
|---|---|
| `app/src/main/java/com/toolbox/allinone/media/LyricsOffsetStore.kt` | 新增（177 行）：文案、偏移模型/清洗、单曲键、格式化、SharedPreferences JSON 存储 |
| `app/src/main/java/com/toolbox/allinone/media/MediaPlayerScreen.kt` | 修改：`LyricsPage` 偏移改持久化；快捷行/摘要行；`LyricsOffsetSettingsDialog`、`LyricsOffsetAdjustBlock` 与清除确认弹窗 |
| `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt` | 修改：新增并置顶 R87 公告 |
| `app/src/main/java/com/toolbox/allinone/ui/screens/OpenSourceScreen.kt` | 修改：置顶 R87 参考分组 |
| `README.md` | 修改：当前版本改 R87，新增 R87 说明与索引 |
| `tools/test_round317_lyrics_offset.py` | 新增（440 行）：R87 静态契约 + Voyage 文案逐字对照 + Python 镜像测试 |
| `tools/test_round316_music_daily_picks.py` | 修改：README 版本标题断言放宽为 R86 及以上（仍固定 v2.6/26） |
| `CHANGELOG_v2.6_R87.md`、`reports/ROUND317_R87_VOYAGE_LYRICS_OFFSET_20261225.md` | 本轮变更记录与报告 |

## 四、验证

- `python3 tools/test_round317_lyrics_offset.py`：检查 Voyage `music_lyrics_offset_*` 10 条中文字符串、离线约束、边界/叠加/清除/格式化/JSON 镜像、播放页持久化接线、公告/开源分组/README、工具数 125、版本 2.6/26、Kotlin 括号配平、长程节点。
- `python3 tools/test_round316_music_daily_picks.py`：R86 回归通过（含放宽后的 README 标题断言）。
- `python3 tools/test_round315_radio_voyage.py`：R85 回归通过。
- 未运行 Gradle/compile/test/assemble/打包/构建；未真机安装；未使用平台浏览器。静态核对不能替代编译与真机验收。

## 五、明确限制与非目标

- **未编译**：`LyricsOffsetStore.kt` 与 `MediaPlayerScreen.kt` 的 Kotlin/Compose 改动尚未经过编译器验证；静态括号配平不能替代编译。风险点：`AlertDialog` 与 `QfTextButton` 参数、`rememberSaveable { mutableStateOf(false) }` 自动 Saver、Composable 内局部函数 `persistOffsetSettings` 捕获状态、`Row` 内 `Modifier.weight(1f, fill = false)`。
- **未真机**：弹窗布局宽度、窄屏摘要行省略、清除确认叠加弹窗、切歌后单曲偏移切换、重启后读取持久化均未实机验证。
- **偏移语义**：正偏移为「歌词延后」（时间轴 +ms），负偏移为「歌词提前」（时间轴 -ms）；全部歌曲偏移与单曲偏移叠加后限制在 ±10 秒内；单曲最多保存 500 首，超出按存储顺序截断。
- **单曲键冲突**：在线曲目按归一化「歌名 + 歌手」共享，同名同歌手的不同版本（现场/伴奏）可能共用单曲偏移；本地文件按 URI 独立，同一首歌本地与在线不共享。
- **数据范围**：只存本机 SharedPreferences，卸载/清除应用数据会丢失；不联网、不上传、不跨设备同步。
- **未新增工具**（工具中心仍 125 项）、未新增依赖/权限/Service/资产；版本号保持 2.6 / 26；未编译/未打包/未真机。
- 【下一步建议】获得编译授权后先跑 `python3 tools/test_round317_lyrics_offset.py` 与增量编译，再真机验收歌词页偏移快捷按钮、偏移设置弹窗、清除全部单曲偏移、切歌/重启持久化与设置面板「时间偏移」同步。

## 六、经验与长程记录

- 经验：`/home/user/.doubao/agent_mode/workspace/experience/qingfeng-toolbox-r87-lyrics-offset.md`
- 报告：`reports/ROUND317_R87_VOYAGE_LYRICS_OFFSET_20261225.md`
- 长程：`.long-horizon/brain/` R87 任务/决策/模式/里程碑节点与 `graph-index.json`、`loop-state.json`。