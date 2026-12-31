# ROUND311 · R81 Voyage 1.1.5 歌词导出 / 导入校验移植报告

日期：2026-12-24
工程：`/home/user/Doubao/chats/38458298403296514/src`
版本：清风工具箱 v2.6（`versionCode 26`，未变更）
参考：官方最新 `voyage-release-1.1.5-arm64-v8a.apk` 解包资源 `res/values-b+zh+Hans/strings.xml`

> 合规声明：按用户长期约束，**本轮未运行任何 Gradle 任务（sync / compile / test / assemble / package / build）**，未安装真机，**未使用平台浏览器**，未复制 Voyage APK 内代码或资源。

## 一、目标与依据

R80 已完成 Voyage 1.1.5 剩余生活在线功能；用户要求“继续下一步开发”。在 1.1.5 相对 1.1.4 的 17 条新增中文字符串中，与清风现有能力最直接对应且无需外部数据/权限的是音乐歌词导出与导入校验：

| 1.1.5 新增 key | 中文字符串（实读） | 清风 R80 前现状 | R81 处理 |
|---|---|---|---|
| `music_lyrics_export` | 导出歌词 | 播放页歌词页无导出；歌词工坊无文件导出 | 两处均新增「导出歌词」SAF 保存 |
| `music_lyrics_export_empty` | 这首歌没有可导出的歌词 | 无空歌词导出提示 | 播放页空态/空列表与歌词工坊空输入均提示 |
| `music_lyrics_exported` | 已导出歌词 | 无导出成功提示 | 写入成功 Toast / 提示条 |
| `music_lyrics_import_empty` | 这个文件里没有认出歌词 | `MusicLyricBinding.bind` 直接绑定，未校验是否识别出歌词 | 先 `LyricTransfer.readImport` 校验，失败不覆盖原绑定并提示 |

- 事实：`/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml` 行 7130–7132、7145 存在上述字符串。
- 事实：播放页已有 `MusicLyricBinding` 与 `lyricPicker`（R77 起支持本地 `.lrc/.qrc/.krc` 绑定）；`LyricsStudioScreen` 只有输入/解析/预览；工程已有 `LyricCodec.decodeBytes` 与 `LyricParser.parseAny` 可复用。
- 【推测】Voyage 1.1.5 的导出/导入可能还包含悬浮控制等其他音乐交互细节，但 R81 只落地能从字符串与现有架构可靠验证的歌词文件闭环；未反编译其实现，也不声称逐像素一致。

## 二、实现的架构与交互

### 1. 公共层 `media/LyricTransfer.kt`

- `data class LyricImportResult(ok, text, lineCount)`：给 UI 提供“是否成功、解码后原文、识别行数”三要素。
- `buildLrc(lines: List<LyricLine>)`：仅导出有文字的行；按 `timeMs` 升序；时间戳固定 `[mm:ss.xx]`（分钟两位、秒两位、十分之一秒取整截断）；台词中的 `\r/\n` 替换为空格；负时间归零；返回以 `\n` 结尾的 UTF-8 可写文本；空歌词返回 `""`。
- `parseImport(bytes)`：`LyricCodec.decodeBytes` 解码（保留 QRC/KRC 二进制或编码识别），`LyricParser.parseAny` 解析（含 MeloX LRC/YRC/QRC/KRC 与 R77 的 MochaLyricsCodec 回退）；解析为空即 `ok=false`，不把乱码或纯文本当歌词。
- `readImport(context, uri)`：`Dispatchers.IO` 上打开 `contentResolver.openInputStream` 读取并校验，任何异常/空文件/空输出都返回 `ok=false`。
- `writeExport(context, uri, lrc)`：`Dispatchers.IO` 上 `openOutputStream(uri, "wt")` 写 UTF-8 并 flush；空文本或 URI 无输出流返回 `false`。
- `suggestedFileName(title, fallback="lyrics")`：替换文件名非法字符 `\ / : * ? " < > |` 及换行/制表符为 `_`，去首尾点/空格，截断 48 字符，空标题回退。

### 2. 播放页歌词页（`MediaPlayerScreen.kt` `LyricsPage`）

- 导出入口：
  - 有歌词时在歌词偏移行下方新增居中的「导出歌词」小按钮；
  - 无歌词空态在「绑定/解除绑定」下也保留入口，点击走 `requestExportLyrics`，空歌词 Toast `EXPORT_EMPTY`。
  - 点击时用原始 `lyrics`（不含播放偏移）生成 LRC，记录 `pendingExportText`，通过 `CreateDocument("text/plain")` 启动 SAF，建议名 `LyricTransfer.suggestedFileName(state.title)`；回调里 IO 写入并 Toast 成功/失败。
- 导入校验：
  - 原 `lyricPicker` 回调改为 `scope.launch`：先 `LyricTransfer.readImport(context, picked)`；
  - `!ok` → Toast `IMPORT_EMPTY` 后 `return@launch`，不调用 `takePersistableUriPermission`/`MusicLyricBinding.bind`，旧绑定与旧歌词保持；
  - `ok` → 持久授权、绑定、`lyricRetryTick++` 触发原重载链路，并 Toast `IMPORTED`。
- 未改变既有歌词来源优先级（手动绑定 → 同名 `.lrc/.qrc/.krc` → 内嵌 → 在线精确/相似 → LrcLib）、逐字渲染、偏移与播放链路。

### 3. 歌词工坊（`LyricsStudioScreen.kt`）

- 新增文件操作行：「导入歌词」`OpenDocument`（`text/*`、`application/octet-stream`、`*/*`）与「导出歌词」`CreateDocument("text/plain")`。
- 导入成功：`input = imported.text.trim()`，`playing = false`，清除错误，提示条显示「已导入歌词（N 行）」，调用 `parse(text)` 自动解析并刷新 Karaoke 预览；导入失败显示错误条 `IMPORT_EMPTY`。
- 导出：`input.isBlank()` 时提示条 `EXPORT_EMPTY`；否则记录 `pendingExportText = input`，建议名 `lyrics.lrc`，写入后提示条显示 `EXPORTED` 或 `EXPORT_FAILED`。
- `parse(text)` 改为显式参数；按钮调用 `parse(input)`，导入调用 `parse(importedText)`，避免默认参数捕获输入状态造成歧义。

## 三、文件变更清单

| 文件 | 类型 | 内容 |
|---|---|---|
| `app/src/main/java/com/toolbox/allinone/media/LyricTransfer.kt` | 新增 93 行 | LRC 导出、导入校验、SAF 读写、安全文件名、文案常量 |
| `app/src/main/java/com/toolbox/allinone/media/MediaPlayerScreen.kt` | 修改（现 3,950 行） | 导入 `Toast`；`lyricPicker` 校验/反馈；`pendingExportText`/`lyricExporter`/`requestExportLyrics`；有歌词/空态导出按钮 |
| `app/src/main/java/com/toolbox/allinone/media/LyricsStudioScreen.kt` | 修改（现 265 行） | SAF 导入/导出、自动解析、错误/成功提示、`parse(text)` 参数化 |
| `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt` | 修改 | R81 公告置顶 |
| `app/src/main/java/com/toolbox/allinone/ui/screens/OpenSourceScreen.kt` | 修改 | R81 Voyage 1.1.5 歌词字符串参考分组置顶 |
| `README.md` | 修改 | 标题 R81、R81 增强说明、详细变更索引 |
| `CHANGELOG_v2.6_R81.md` | 新增 | 变更记录 |
| `reports/ROUND311_R81_VOYAGE_LYRICS_TRANSFER_20261224.md` | 新增 | 本报告 |

未新增 Gradle 依赖、资产或第三方许可；`THIRD_PARTY_NOTICES.md` 无需新增章节（未打包 Voyage 代码/资源）。

## 四、验证记录（静态与镜像，未编译）

1. **括号/词法配平**：对 3 个改动 Kotlin 文件去除字符串/字符/注释后检查 `()[]{}`，全部配平：
   - `LyricTransfer.kt`（93 行）OK
   - `MediaPlayerScreen.kt`（3,950 行）OK
   - `LyricsStudioScreen.kt`（265 行）OK
2. **调用点核对**：`grep` 确认 `LyricTransfer.buildLrc/readImport/writeExport/suggestedFileName` 在播放页与歌词工坊均被调用；`EXPORT_EMPTY/EXPORTED/EXPORT_FAILED/IMPORT_EMPTY/IMPORTED` 全部有 UI 使用；没有未接线死常量。
3. **Voyage 串一致性**：`strings.xml` 实读值与本轮常量逐字比对：导出歌词 / 这首歌没有可导出的歌词 / 已导出歌词 / 这个文件里没有认出歌词 一致。
4. **Python 镜像逻辑测试**：按 Kotlin 规则重写 `buildLrc` 与 `suggestedFileName`，验证：
   - 空列表/纯空白返回空串；
   - 输入 `12000/0/8500/5000 空/-500/12345` 输出 `[00:00.00]负时间\n[00:00.00]开头\n[00:08.50]逐字高亮\n[00:12.00]离线预览\n[00:12.34]多 行\n`；
   - 文件名 `晴天` → `晴天.lrc`，非法字符转 `_`，纯点/空格 → `lyrics.lrc`，60 字符截断到 48 + `.lrc`。
5. **未做**：Gradle 编译/单测/打包/真机、layoutlib 截图、系统 SAF 文件提供方实测。静态核对不能替代编译与真机验收。

## 五、事实、推测与剩余风险

- 【事实】R81 仅新增自有 Kotlin 源码与文档，不引入新依赖，不改工具中心条目数（仍 124）与版本号（2.6 / 26）。
- 【事实】导出是行级 LRC，不保留逐字时间、译文、罗马音；导入时这些信息不会从导出文件恢复。
- 【推测】播放页歌词偏移行下方新增一行「导出歌词」在常见 360–420dp 宽度手机上应能单行显示，但未真机验证，需注意小屏/大字号布局。
- 【风险】`CreateDocument("text/plain")` 在某些文件提供方可能对 `.lrc` 扩展名做自动补全；`openOutputStream(uri, "wt")` 对极少数 Provider 可能不支持，如真机遇到可回退 `"w"`。
- 【风险】`readImport` 依赖 `LyricParser.parseAny` 能识别该文件格式；纯文本无时间戳或损坏加密文件会提示“这个文件里没有认出歌词”，这是按 Voyage 字符串语义的预期行为。
- 【风险】未编译条件下无法排除 Kotlin/Compose 导入或类型推断的边缘问题；主要检查点为 `MediaPlayerScreen` 的 `Toast` 导入、`LyricsPage` 局部 lambda 捕获状态以及 `LyricsStudioScreen` 的 `parse(text)` 调用。