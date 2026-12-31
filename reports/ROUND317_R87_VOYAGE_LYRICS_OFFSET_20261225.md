# ROUND317 · R87 Voyage 1.1.5 歌词偏移持久化（单曲 + 全局）移植报告

日期：2026-12-25
工程：`/home/user/Doubao/chats/38458298403296514/src`
版本：清风工具箱 v2.6（`versionCode 26`，未变更）
参考：官方最新 `voyage-release-1.1.5-arm64-v8a.apk` 解包资源 `res/values-b+zh+Hans/strings.xml`（`music_lyrics_offset_*`，第 7151–7160 行）

> 合规声明：按用户长期约束，**本轮未运行任何 Gradle 任务（sync / compile / test / assemble / package / build）**，未安装真机，**未使用平台浏览器**，未复制 Voyage APK 内代码或资源，未调用 Voyage 在线接口，未新增网络请求。

## 一、目标与依据

用户给出「继续下一步开发」后，R87 接续 R86 的 Voyage 最新版功能移植路线。先对 Voyage 1.1.5 剩余候选做了清点：

- `xiangqi_*`（约 456 条）：需要新增中国象棋工具与大量页面，会改动工具中心数量并触发 R85/R86 旧回归中「工具中心 == 125」的硬断言；本轮不选。
- `music_mix_*`（智能过渡 / 交叉淡化 / 节拍对齐）：涉及真实双播放器音频处理与时间同步，未编译条件下风险偏高；本轮不选。
- `music_lyrics_offset_*`（第 7151–7160 行，共 10 条）：范围清晰、可完全本地实现、无需新增工具/权限/依赖，且清风播放页歌词页原本只有内存态偏移；本轮选定。

| Voyage 1.1.5 字符串 key | 中文字符串（实读） | 行号 | 清风 R87 落地 |
|---|---|---|---|
| `music_lyrics_offset_clear_confirm` | 清除全部单曲偏移？ | 7151 | 「清除全部单曲偏移」二次确认弹窗标题 |
| `music_lyrics_offset_earlier` | 歌词提前 | 7152 | `LyricsOffsetText.EARLIER`，负偏移语义 |
| `music_lyrics_offset_earlier_value` | 提前 %1$s 秒 | 7153 | `formatLyricsOffsetLabel(负值)` 模板，保留 `%1$s` |
| `music_lyrics_offset_global` | 全部歌曲偏移 | 7154 | 设置弹窗全局行、歌词页摘要行 |
| `music_lyrics_offset_later` | 歌词延后 | 7155 | `LyricsOffsetText.LATER`，正偏移语义 |
| `music_lyrics_offset_later_value` | 延后 %1$s 秒 | 7156 | `formatLyricsOffsetLabel(正值)` 模板，保留 `%1$s` |
| `music_lyrics_offset_none` | 未调整 | 7157 | 0 偏移显示文案 |
| `music_lyrics_offset_track` | 调整歌词时间 | 7158 | 偏移设置弹窗标题 |
| `music_lyrics_offset_tracks` | 单曲偏移 | 7159 | 设置弹窗单曲行、摘要行、计数说明 |
| `music_lyrics_offset_tracks_count` | 已调整 %1$d 首 | 7160 | `formatLyricsOffsetTracksCount`，保留 `%1$d` |

- 事实：清风 `media/MediaPlayerScreen.kt` 的 `LyricsPage` 现有实现为 `var lyricOffsetMs by rememberSaveable(audioUri) { mutableIntStateOf(0) }`，只存在页面内存；UI 有「歌词偏移」+ `-0.2s` / 当前秒数 / `+0.2s` / `归零`；`displayedLyrics` 把 `timeMs`、`words.startMs`、`romanizationWords.startMs` 加 `shift` 并 `coerceAtLeast(0L)`。
- 事实：`LyricInfo.offsetMs` 已被 `LaunchedEffect(lyricInfo, lyricOffsetMs) { onInfo(lyricInfo.copy(offsetMs = lyricOffsetMs)) }` 回传外层，设置面板 `TrackInfoRow("时间偏移", ...)` 已可显示。
- 【决策】R87 做「持久化歌词偏移」：
  - 新增 `media/LyricsOffsetStore.kt`：两层偏移（`globalMs` 全部歌曲 + `trackOffsets` 单曲）叠加，统一 ±10 秒夹紧；
  - 单曲键：本地 `content://` / `file://` 用 URI；在线曲目用归一化「歌名 + 歌手」，同一首歌跨音源共享；标题空回退 URI，再回退 `unknown`；
  - 歌词页保留 ±0.2s 快捷按钮（只调整本曲单曲偏移），新增摘要行与「偏移设置」弹窗（全局/单曲各自调整、归零、`已调整 N 首`、本曲生效偏移、清除全部单曲偏移二次确认）；
  - 纯本机 SharedPreferences，不联网、不上传；未新增工具（工具中心仍 125 项）、未新增依赖/权限/Service/资产，版本号 2.6 / 26。
- 【明确非目标】不运行 Gradle、不使用平台浏览器、不复制 Voyage APK 代码/资源、不抓取 Voyage 在线接口、不新增系统悬浮窗或通知权限、不改版本号、不做跨设备同步。

## 二、实现的架构与交互

### 1. `media/LyricsOffsetStore.kt`（新增，177 行）

- `LyricsOffsetText`：与 Voyage 1.1.5 `music_lyrics_offset_*` 逐字对应的 10 条中文串/模板（`提前 %1$s 秒`、`延后 %1$s 秒`、`已调整 %1$d 首` 保留原始占位符，传给 `String.format(Locale.ROOT, template, arg)` 使用）；另定义自有 UI 串：`清除全部单曲偏移`、`清除`、`取消`、`完成`、`偏移设置`、`归零`、`STEP_HINT`（正值延后/负值提前/单曲叠加全局）、`CLEAR_HINT`（仅清单曲、保留全局）。
- `LyricsOffsetSettings` 数据类：
  - 字段 `globalMs: Int = 0`、`trackOffsets: Map<String, Int> = emptyMap()`；
  - `trackOffset(key)`、`effectiveOffset(key)`（`global + track` 再夹紧 `[-10_000, 10_000]`）、`adjustedTrackCount`（非 0 单曲数）；
  - `sanitized()`：全局夹紧 ±10 秒；遍历 `trackOffsets` 时键 `trim().take(512)`、空键丢弃、值夹紧 ±10 秒、0 值丢弃、最多保留 500 条（`linkedMapOf` 保持插入顺序）；
  - `withGlobal(ms)`、`adjustGlobal(deltaMs)`、`withTrack(key, ms)`、`adjustTrack(key, deltaMs)`（先 `trim().take(512)` 再读当前值叠加）、`clearTrack(key)`、`clearAllTracks()`（只空单曲表，保留全局）。
- `lyricsTrackKey(uri, title, artist)`：
  - `content://` / `file://` 直接返回 `uri:<rawUri>`（本地文件稳定，避免标题/歌手元数据晚到导致键从 `uri:` 跳变到 `song:`）；
  - 其他 URI 且标题非空：`song:<title.trim().lowercase(Locale.ROOT)>|<artist.trim().lowercase(Locale.ROOT)>`（同一首歌在 QQ/网易等不同音源共享单曲偏移）；
  - 标题为空且 URI 非空：`uri:<rawUri>`；全空：`unknown`。
- 格式化：
  - `formatLyricsOffsetSeconds(ms)`：`abs(ms)/1000f` 一位小数（`Locale.US`）；
  - `formatLyricsOffsetSigned(ms)`：`+0.2s` / `-0.2s` / `0.0s`；
  - `formatLyricsOffsetLabel(ms)`：0 → `未调整`；正 → `延后 0.2 秒`；负 → `提前 0.2 秒`；
  - `formatLyricsOffsetTracksCount(count)`：`已调整 N 首`（负数当 0）。
- `LyricsOffsetStore`：
  - SharedPreferences 名 `qf_lyrics_offset_v1`，key `offsets_json`；
  - `encode` 写 `{"globalMs": Int, "trackOffsets": {key: ms}}`（写入前 `sanitized()`）；
  - `decode` 读 `globalMs`（`optInt` 默认 0）与 `trackOffsets`（`optJSONObject` + `keys()` 遍历，跳过 0），返回 `sanitized()`；
  - `load`：无值返回默认；有值 `runCatching { decode(raw) }.getOrDefault(LyricsOffsetSettings())`，损坏 JSON / 非对象等回退默认；
  - `save`：`sanitized()` 后 `putString(KEY, encode(...)).apply()`。
- 离线核对：无 `java.net` / `HttpURLConnection` / `openConnection` / `okhttp` / `URL(` / `http://` / `https://` / Retrofit；仅 `android.content.Context`、`org.json.JSONObject`、`java.util.Locale`、`kotlin.math.abs`。

### 2. `media/MediaPlayerScreen.kt`（修改 `LyricsPage` + 新增两个私有 Composable）

- 状态替换（`LyricsPage` 顶部）：
  - 删除 `var lyricOffsetMs by rememberSaveable(audioUri) { mutableIntStateOf(0) }`；
  - 新增 `trackKey = remember(audioUri, state.title, state.artist) { lyricsTrackKey(audioUri.toString(), state.title, state.artist) }`；
  - 新增 `var offsetSettings by remember { mutableStateOf(LyricsOffsetStore.load(context)) }`；
  - 新增 `var showOffsetDialog by rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }`、`showClearOffsetsConfirm`；
  - 计算 `trackOffsetMs`、`globalOffsetMs`（夹紧后用于展示）与 `lyricOffsetMs = offsetSettings.effectiveOffset(trackKey)`；
  - `fun persistOffsetSettings(next)`：`val safe = next.sanitized(); offsetSettings = safe; LyricsOffsetStore.save(context, safe)`；
  - `LaunchedEffect(lyricInfo, lyricOffsetMs) { onInfo(lyricInfo.copy(offsetMs = lyricOffsetMs)) }` 保留，外层设置面板「时间偏移」显示的是叠加后的有效偏移。
- 歌词时间轴：`displayedLyrics = remember(lyrics, lyricOffsetMs)` 与逐字/罗马音 `shift`、`coerceAtLeast(0L)` 逻辑保持不变；偏移来源改为持久化有效值。
- 歌词页偏移快捷行：
  - 保留「歌词偏移」+ `-0.2s`（`offsetSettings.adjustTrack(trackKey, -200)`）+ `formatLyricsOffsetSigned(lyricOffsetMs)` + `+0.2s` + 单曲非 0 时的「归零」（`clearTrack(trackKey)`，只清本曲）；
  - 新增摘要行：`单曲偏移 {提前/延后/未调整} · 全部歌曲偏移 {提前/延后/未调整}` + 「偏移设置」按钮（`showOffsetDialog = true`）；摘要文本 `maxLines = 1` + `Ellipsis` + `Modifier.weight(1f, fill = false)`，避免窄屏挤压按钮。
- 新增 `LyricsOffsetSettingsDialog(settings, trackKey, onSettingsChange, onRequestClearAll, onDismiss)`：
  - `AlertDialog` 标题 `调整歌词时间`；正文 `Column(spacedBy(10.dp))`：说明、全部歌曲偏移块、单曲偏移块、`单曲偏移 · 已调整 N 首`、`本曲生效偏移：{…}`、「清除全部单曲偏移」按钮（`adjustedTrackCount == 0` 时 `enabled = false`）；
  - `LyricsOffsetAdjustBlock`：第一行标签 + 当前值，第二行 `-0.2s` / `+0.2s` / 非 0 时「归零」；全局块调 `settings.adjustGlobal(±200)` / `withGlobal(0)`，单曲块调 `settings.adjustTrack(trackKey, ±200)` / `clearTrack(trackKey)`；
  - 确认按钮「完成」关闭弹窗。
- 新增清除确认 `AlertDialog`（`showClearOffsetsConfirm`）：标题 `清除全部单曲偏移？`，正文说明只清单曲偏移、保留全部歌曲偏移；确认调用 `offsetSettings.clearAllTracks()` 并关闭确认；取消/点外部关闭不修改。
- 复用既有组件：`AlertDialog`（文件已有导入）、`TextButton`（文件顶部 `import ...QfTextButton as TextButton`，已验证支持 `enabled`、`contentPadding`）、`MaterialTheme` 颜色；未新增导入依赖/图标库。

### 3. 测试与文档接线

- 新增 `tools/test_round317_lyrics_offset.py`（440 行）：
  - Voyage 10 条 `music_lyrics_offset_*` 逐字对照；
  - Python 镜像纯函数：`lyrics_track_key`（本地 URI/在线归一化/跨源共享/空标题）、`sanitize`（±10 秒夹紧、去 0、空键、500 上限、512 截断）、`effective_offset`（叠加与夹紧、曲目隔离）、`adjust_track`/`adjust_global`/`clear_track`/`clear_all_tracks`、`format_label`/`format_signed`/`format_count`、JSON 往返与损坏回退；
  - Kotlin 契约：`LyricsOffsetStore.kt` 离线与常量；`MediaPlayerScreen.kt` 持久化调用、弹窗、旧内存状态移除、`displayedLyrics` 仍以 `lyricOffsetMs` 为 key、`onInfo` 回传有效偏移；
  - 公告/开源分组/README 顺序与声明；工具数 125；版本 2.6/26；词法括号配平；长程节点。
- 修改 `tools/test_round316_music_daily_picks.py`：原断言硬编码 README 标题 `当前版本（v2.6 / versionCode 26，R86 持续增强）`；R87 标题升级后改为正则 `当前版本（v2.6 / versionCode 26，R(8[6-9]|9\d+) 持续增强）`，仍校验版本保持 v2.6/26 且 R86 文档链接与条目顺序保留。
- `core/AppVersion.kt`：新增 `ANNOUNCEMENT_BODY_2026_12_25_R87` 并置顶 `id = "v2_6_lyrics_offset_r87_2026_12_25"`，标题「2.6 增强：歌词偏移持久化（单曲 + 全局）」；正文说明单曲/全局、弹窗、单曲键、边界、未新增工具 125、未新增依赖/权限/Service/资产、未编译。
- `ui/screens/OpenSourceScreen.kt`：置顶分组「R87 Voyage 1.1.5 歌词偏移持久化」，声明仅参考 `music_lyrics_offset_*` 字符串语义、自有实现、不联网。
- `README.md`：当前版本标题改 R87，新增 R87 增强条目（含限制与文档链接）并更新详细变更索引。

## 三、静态核对发现与修正

1. **占位符逐字对齐（已修）**：初稿 `LyricsOffsetText` 将 Voyage 模板 `提前 %1$s 秒` / `延后 %1$s 秒` 写成了 `%s`；改为保留 `%1$s`，`String.format(Locale.ROOT, template, seconds)` 单位参数即可。`已调整 %1$d 首` 同样保留。测试直接逐字对照 Voyage 资源值。
2. **`adjustTrack` 键 trim 不一致（已修）**：初稿 `adjustTrack` 用未 trim 的 `key` 读取 `trackOffset`，而 `withTrack` 会 trim/截 512；已改为先 `val safeKey = key.trim().take(MAX_KEY_LENGTH)` 再读取叠加，与 Python 镜像 `adjust_track` 保持一致。
3. **旧内存状态必须移除（静态契约覆盖）**：测试断言 `var lyricOffsetMs by rememberSaveable` 不存在、`lyricOffsetMs` 不能由旧公式赋值，避免出现「持久化写了但 UI 仍用局部变量」的假接线。
4. **R86 回归断言与新标题冲突（已修）**：R86 测试硬编码 `R86 持续增强` 会让后续任意一轮升级 README 标题都红灯；按「版本不升、保留历史条目」的语义放宽为 R86+ 正则，避免每轮改旧测试逻辑。
5. **组件签名核对（已核对）**：`QfTextButton` 实读支持 `enabled` / `contentPadding`（`QfButtons.kt` 第 142–165 行）；`MediaPlayerScreen.kt` 已有 `AlertDialog` 导入与 `TextButton` 别名；`Column`、`Row`、`Arrangement`、`PaddingValues`、`TextOverflow` 均已有导入；未新增 import。
6. **`rememberSaveable` 布尔弹窗状态**：`rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }` 依赖 Compose 自动 Saver（MutableState 支持）；同时用全限定名避免与已有 `mutableStateOf` 导入混淆。若编译时报 Saver 推断问题，可改为 `remember { mutableStateOf(false) }`（非关键状态）。
7. **本地 URI 与在线元数据键分工（设计确认）**：本地曲目在 `state.title` 可能尚未加载时就播放，若用标题键会导致先写入 `uri:` 后切到 `song:` 找不到本曲偏移；因此本地 `content://` / `file://` 固定用 URI，在线用归一化「歌名 + 歌手」实现跨源共享。已在报告与测试中明确冲突边界（同名同歌手不同版本会共用）。
8. **偏移方向与时间轴（核对）**：沿用原清风语义，正值「歌词延后」= 显示时间 `+shift`，负值「歌词提前」= `-shift`，并保留 `coerceAtLeast(0L)` 防负时间；与 Voyage `later_value` / `earlier_value` 文案对应。`displayedLyrics` 的 `timeMs`、`words.startMs`、`romanizationWords.startMs` 三处均加 `shift`，未改逐字逻辑。

## 四、文件变更清单

| 文件 | 类型 | 内容 |
|---|---|---|
| `app/src/main/java/com/toolbox/allinone/media/LyricsOffsetStore.kt` | 新增 | 177 行：Voyage 偏移文案常量、`LyricsOffsetSettings` 清洗/叠加/调整/清除、单曲键、格式化、SharedPreferences JSON 存储 |
| `app/src/main/java/com/toolbox/allinone/media/MediaPlayerScreen.kt` | 修改 | `LyricsPage` 偏移改持久化有效值；快捷行 ±0.2s/归零/摘要/偏移设置；`LyricsOffsetSettingsDialog`、`LyricsOffsetAdjustBlock`、清除确认弹窗 |
| `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt` | 修改 | 新增并置顶 R87 公告（`v2_6_lyrics_offset_r87_2026_12_25`） |
| `app/src/main/java/com/toolbox/allinone/ui/screens/OpenSourceScreen.kt` | 修改 | 置顶 R87 参考分组 |
| `README.md` | 修改 | 当前版本改 R87，新增 R87 说明与文档索引 |
| `tools/test_round317_lyrics_offset.py` | 新增 | 440 行：R87 静态契约 + Voyage 文案逐字对照 + Python 镜像纯函数测试 |
| `tools/test_round316_music_daily_picks.py` | 修改 | README 标题断言放宽为 R86 及以上（仍固定 v2.6/26） |
| `CHANGELOG_v2.6_R87.md` | 新增 | 本轮变更记录 |
| `reports/ROUND317_R87_VOYAGE_LYRICS_OFFSET_20261225.md` | 新增 | 本报告 |

未修改：`ui/screens/ToolsScreen.kt`（工具数仍 125）、`ui/QfRoutes.kt` / `ui/MainScreen.kt`（无新路由）、`app/build.gradle.kts`（2.6 / 26）、`AndroidManifest.xml`（无新权限/Service）。

## 五、验证命令与结果

- `python3 tools/test_round317_lyrics_offset.py`
  - 覆盖：Voyage `music_lyrics_offset_*` 10 条逐字；`LyricsOffsetStore.kt` 离线无网络调用、常量与 500/512/±10 秒边界；`MediaPlayerScreen.kt` 持久化接线、弹窗、确认、旧内存态移除、`displayedLyrics`/`onInfo`；Python 镜像单曲键、清洗、叠加、调整/清除、格式化、JSON 往返与损坏回退；公告/开源分组/README 顺序与限制声明；工具数 125；版本 2.6/26；Kotlin 词法括号配平；长程节点与 `loop-state` 完成检查。
  - 结果：通过（0 失败）。
- `python3 tools/test_round316_music_daily_picks.py`
  - 结果：通过（R86 静态契约 + 镜像纯函数回归，0 失败）。
- `python3 tools/test_round315_radio_voyage.py`
  - 结果：通过（R85 静态契约 + 镜像纯函数回归，0 失败）。
- 未运行 Gradle 编译/单测/打包，未真机安装，未使用平台浏览器；上述结果仅代表源码/文案/纯函数镜像与静态契约核对。

## 六、限制与风险

- **未编译**：新增 177 行 Kotlin 与 `MediaPlayerScreen.kt` 内约 100 行 Compose 改动尚未经过 Kotlin/Compose 编译器验证；静态括号配平不能替代编译。风险点：`rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }` 的 Saver、Composable 内局部函数捕获状态、`Row` 内 `Modifier.weight(1f, fill = false)`、`AlertDialog` 内 `TextButton(enabled=...)` 与 `QfTextButton` 别名参数。
- **未真机**：歌词页快捷行、摘要行窄屏省略、偏移设置弹窗宽度与滚动、清除确认弹窗叠加、切歌后单曲偏移切换、退出重进/重启后的持久化、外层设置面板「时间偏移」同步均未实机验证。
- **未做系统级弹窗截图**：按约束不使用平台浏览器、不运行 layoutlib/截图构建。
- **语义边界**：偏移单层与叠加结果均限制 ±10 秒；单曲最多 500 首，超出按 `trackOffsets` 顺序截断；值为 0 的单曲不存储，「已调整 N 首」只计非 0 项；负偏移导致时间轴小于 0 时按 0 处理（沿用原逻辑）。
- **键冲突**：在线曲目按「歌名 + 歌手」小写归一化，同名同歌手不同版本（现场/伴奏/翻唱）会共用单曲偏移；本地文件按 URI 独立，同一首歌本地与在线不共享；本地文件若 URI 因 SAF/重命名变化，旧单曲偏移不会自动迁移。
- **数据生命周期**：仅本机 SharedPreferences，卸载/清除应用数据会丢失；不联网、不上传、不跨设备同步；无导入/导出入口（Voyage 本轮字符串未要求）。
- **未新增工具**（工具中心仍 125 项）、未新增依赖/权限/Service/资产；版本号保持 2.6 / 26；未编译/未打包/未真机。

## 七、下一步建议

1. 获得编译授权后，先跑 `python3 tools/test_round317_lyrics_offset.py`、R86/R85 回归与增量 Kotlin 编译，优先验证 `rememberSaveable` 布尔状态、局部函数 `persistOffsetSettings` 与 `QfTextButton(enabled=...)` 是否通过编译。
2. 真机验收：歌词页 `-0.2s/+0.2s/归零`、摘要行、偏移设置弹窗全局/单曲调整、清除全部单曲偏移二次确认、切歌后单曲偏移切换、退出歌词页与杀进程重启后的持久化、设置面板「时间偏移」同步。
3. 若后续要支持跨设备同步或导入/导出，可复用 `LyricsOffsetStore` 的 JSON 编解码，另立路由/入口并明确隐私边界。
4. 后续继续消化 Voyage 1.1.5 时，可从 `music_mix_*` 中先挑纯本地、无需双播放器的子项，或先清点 `xiangqi_*` 等新工具类功能并由用户确认是否允许工具中心数量变化与更新旧回归断言。

## 八、经验与长程记录

- 经验：`/home/user/.doubao/agent_mode/workspace/experience/qingfeng-toolbox-r87-lyrics-offset.md`
- 变更记录：`CHANGELOG_v2.6_R87.md`
- 长程：`.long-horizon/brain/` R87 任务/决策/模式/里程碑节点与 `graph-index.json`、`loop-state.json`。