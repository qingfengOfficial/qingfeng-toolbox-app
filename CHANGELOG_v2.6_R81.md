# 清风工具箱 v2.6 · R81 变更记录（Voyage 1.1.5 歌词导出 / 导入校验）

日期：2026-12-24
版本：`versionName = "2.6"`、`versionCode = 26`（保持不变）
范围：接着 R80，按官方最新 **Voyage 1.1.5** 相对 1.1.4 新增的音乐歌词字符串（`music_lyrics_export`、`music_lyrics_export_empty`、`music_lyrics_exported`、`music_lyrics_import_empty`），补齐清风播放页与歌词工坊的歌词导出 / 导入校验闭环。

> 重要：按用户长期约束，**本轮未运行 Gradle / compile / test / assembleRelease / 打包 / 构建**，未进行真机安装，也未使用平台浏览器。以下为源码、交互接线与文档交付；静态核对与逻辑镜像不能替代编译和真机验收。

## 一、背景与范围

- 事实：`/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml` 中可见 1.1.5 新增串：
  - `music_lyrics_export` = 「导出歌词」
  - `music_lyrics_export_empty` = 「这首歌没有可导出的歌词」
  - `music_lyrics_exported` = 「已导出歌词」
  - `music_lyrics_import_empty` = 「这个文件里没有认出歌词」
- 事实：清风在此前版本已有本地歌词绑定（`MusicLyricBinding` + 播放页 SAF 选择 `.lrc/.qrc/.krc`），但**没有导出**，导入也未校验文件里是否真的有可识别歌词；歌词工坊（R77）只有文本输入/解析/预览，没有文件导入导出。
- 本轮目标：不新增工具与依赖，复用现有 `LyricParser.parseAny` / `LyricCodec.decodeBytes` 与 SAF 流程，补上两处歌词场景的导入导出与提示。

## 二、实现内容

### 1. 新增公共层 `media/LyricTransfer.kt`（93 行）

| 能力 | 实现 |
|---|---|
| 导出 LRC | `buildLrc(lines)`：过滤空文本行，按 `timeMs` 排序，输出 `[mm:ss.xx]台词\n`（负时间归零、换行折叠为空格）；空歌词返回空串 |
| 导入校验 | `parseImport(bytes)`：`LyricCodec.decodeBytes` 解码 QRC/KRC/XML/编码后，用 `LyricParser.parseAny` 确认至少识别出一行；否则 `ok=false` |
| SAF 读取 | `readImport(context, uri)`：IO 线程读取并校验，异常/空文件返回 `ok=false`，不抛出到 UI |
| SAF 写入 | `writeExport(context, uri, lrc)`：IO 线程以 `wt` 打开输出流写 UTF-8；空文本或写入异常返回 `false` |
| 安全文件名 | `suggestedFileName(title, fallback)`：替换 `\ / : * ? " < > |` 与换行/制表符为 `_`，去首尾点/空格，最长 48 字符，空标题回退 `lyrics.lrc` |
| 提示文案 | `EXPORT_EMPTY`、`EXPORTED`、`EXPORT_FAILED`、`IMPORT_EMPTY`、`IMPORTED` 集中管理，与 Voyage 1.1.5 新增串对齐 |

### 2. 播放页歌词页（`media/MediaPlayerScreen.kt`）

- 新增「导出歌词」入口：有歌词时显示于歌词偏移行下方；无歌词空态也保留入口，点击时提示「这首歌没有可导出的歌词」。
- 点击导出：`LyricTransfer.buildLrc(lyrics)` → 通过 `ActivityResultContracts.CreateDocument("text/plain")` 选择保存位置，默认文件名 `LyricTransfer.suggestedFileName(state.title)` → 写入成功后 Toast「已导出歌词」，失败提示「导出歌词失败，请检查保存位置」。
- 本地歌词绑定升级：SAF 选文件后先在 IO 线程 `LyricTransfer.readImport` 校验；无法识别时 Toast「这个文件里没有认出歌词」且**不绑定、不覆盖**原有歌词；通过后才 `takePersistableUriPermission`、`MusicLyricBinding.bind`、触发歌词重载并 Toast「已导入歌词」。

### 3. 歌词工坊（`media/LyricsStudioScreen.kt`）

- 新增「导入歌词」：SAF 选择文本/任意文件 → `LyricTransfer.readImport` 解码并校验；失败显示错误条「这个文件里没有认出歌词」；成功回填文本、清除旧预览、提示「已导入歌词（N 行）」并自动解析预览。
- 新增「导出歌词」：把当前输入框文本经 SAF 保存为 `.lrc`；空输入提示「这首歌没有可导出的歌词」；写入成功/失败在页面提示条显示「已导出歌词」/「导出歌词失败，请检查保存位置」。
- `parse(text)` 改为显式传入文本，方便导入后立即解析同一份内容；编辑输入时清除旧提示。

## 三、修改与新增文件

| 文件 | 变更 |
|---|---|
| `app/src/main/java/com/toolbox/allinone/media/LyricTransfer.kt` | 新增（93 行） |
| `app/src/main/java/com/toolbox/allinone/media/MediaPlayerScreen.kt` | 歌词页新增导出、导入校验/提示与 `Toast` 导入 |
| `app/src/main/java/com/toolbox/allinone/media/LyricsStudioScreen.kt` | 新增 SAF 导入/导出按钮、自动解析、错误/成功提示 |
| `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt` | 新增 R81 公告并置顶（版本仍 2.6 / 26） |
| `app/src/main/java/com/toolbox/allinone/ui/screens/OpenSourceScreen.kt` | 置顶 R81 Voyage 1.1.5 歌词字符串参考说明 |
| `README.md` | 当前版本标题与 R81 增强说明、详细变更索引 |
| `CHANGELOG_v2.6_R81.md`、`reports/ROUND311_R81_VOYAGE_LYRICS_TRANSFER_20261224.md` | 本轮变更记录与报告 |

## 四、验证结果（静态/逻辑镜像，未编译）

- 括号/词法配平检查：`LyricTransfer.kt`、`MediaPlayerScreen.kt`（3,950 行）、`LyricsStudioScreen.kt`（265 行）均通过。
- 调用链核对：`LyricTransfer` 的 `buildLrc/readImport/writeExport/suggestedFileName` 在播放页与歌词工坊均有调用；文案常量与 Voyage 1.1.5 四个新增串逐字一致。
- Python 镜像核对 LRC 生成逻辑：空列表/纯空白返回空串；时间戳格式 `[mm:ss.xx]`；空白行过滤；负时间归零；换行折叠；安全文件名替换非法字符、空标题回退 `lyrics.lrc`、超长截断 48 字符。
- 未运行 Gradle 编译/打包、未真机验证；未新增依赖、未新增工具（工具中心仍 124 项）。

## 五、已知限制与风险

- 导出为**行级 LRC**：不保留 YRC/QRC/KRC 的逐字时间、译文与罗马音；重新导入后按普通 LRC 行播放。
- 导入校验依赖 `LyricParser.parseAny` 的可识别格式；纯文本无时间戳、损坏的加密文件会按「这个文件里没有认出歌词」拒绝。
- SAF 保存 MIME 为 `text/plain`，少数文件提供方可能按自身规则处理 `.lrc` 扩展名，需要真机确认；写入模式 `wt` 在极端第三方 Provider 上可能需要回退为默认 `w`。
- 未真机实测 Toast/提示条、空态按钮新增行的排版与安全区；静态检查不能替代编译与真机验收。