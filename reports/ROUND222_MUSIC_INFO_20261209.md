# Round222 — 音乐歌曲信息展示与歌词校准

- 日期：2026-12-09
- 版本：2.3 / versionCode 92（对外版本仍为 2.3）
- 范围：播放页歌曲信息、歌词信息、迷你播放器；只改源码，未编译、未构建 APK。

## 完成内容

### 1. 歌曲信息面板四分区
`MediaPlayerScreen.kt` 的 `TrackInfoSheet` 重写为“概览 / 音质 / 来源 / 歌词”四个 `FilterChip` 分区，使用 `TrackInfoCard` 卡片容器和统一 `TrackInfoRow` 行组件，替代原先单页长列表。

- 概览：播放状态、进度、缓冲、剩余、下一首、队列、倍速、专辑、专辑艺术家、年份、曲风、曲目编号、作曲、格式、大小、来源主机。
- 音质：实际音质、请求音质、回退原因、实测码率、采样率、声道、位深、编码、文件大小、时长。
- 来源：实际音源、取链方式、链接有效期、接口模式、来源主机、音源健康、网络策略与预估流量。
- 歌词：来源、匹配方式、时间偏移与能力说明。

### 2. 本地音频真实参数与标签
新增 `AudioTechnicalInfoReader.kt`：

- `MediaExtractor` 读取音频轨 MIME、码率、采样率、声道、位深。
- `MediaMetadataRetriever` 读取专辑艺术家、年份、曲风、作曲及曲目编号兜底。
- `ContentResolver` 读取文件大小；`OpenableColumns.SIZE` 兜底。
- 轻量 ID3v2（TPE2/TYER/TDRC/TDRL/TCON/TRCK/TCOM）与 FLAC Vorbis Comment（ALBUMARTIST/DATE/YEAR/GENRE/TRACKNUMBER/COMPOSER）解析。
- 仅对 `content://`、`file://` 和无 scheme 的本地 URI 读取，不对 `http(s)` 额外发请求；所有读取均捕获异常，失败返回空模型。
- 标签解析失败不会影响播放；读取在 IO 线程，结果只在当前 URI 仍匹配时写回。

### 3. 音质回退、来源与链接有效期
`MusicPlaybackController` 在取链后写入：

- 实际音质标签与请求音质标签；
- 用户非“自动”且实际低于请求时的回退原因；
- 取链方式（缓存命中 / 实时解析）；
- 从 `expires`、`expire`、`expiry`、`deadline`、`e` 查询参数解析链接到期时间；无法解析显示“音源未返回有效期”，参数显示已过期时提示“链接参数显示已过期”。

`MediaPlaybackState` 增加 `technicalInfo`、`tagInfo`、`requestedQuality`、`qualityFallbackReason`、`sourceLinkNote`；`MediaRepository.setQueue` 与 `MediaPlaybackRepository` 同步扩展，并在 `setMedia`/`setQueue`/队列切歌后异步刷新本地音频详情。

### 4. 歌词来源、匹配方式与偏移校准
`LyricsPage` 新增 `onInfo`，按来源写入：

- 本地 `.lrc/.qrc/.krc` → 本地歌词；
- 内嵌 → 内嵌歌词；
- 歌曲 ID 直连 → 在线歌词 / 歌曲 ID 直连 · 缓存优先；
- 精确匹配 / 相似匹配 → 在线歌词 + 平台；
- LrcLib → 在线逐行歌词 · 兜底匹配；
- 手动选择候选 → 在线歌词 / 手动选择 + 平台。

新增 `lyricOffsetMs`：范围 ±10 秒、步进 0.2 秒，显示行时间、逐字开始时间与罗马音逐字时间同步平移；歌词页顶部提供 `-0.2s`、`+0.2s` 与归零控件。

同时修复一个原有语义错误：歌词匹配回调原先会把歌词平台写入 `playbackSource`、把歌词音质写入 `playbackQuality`，导致歌曲信息被歌词平台覆盖。现在 `onMatched` 只补封面，不再改写实际取链的音源/音质。

### 5. 迷你播放器信息
`MediaMiniPlayer` 第二行改为动态 `buildList`：歌手 + 专辑（无专辑时用音源）+ 非空音质，窄屏仍单行省略。

## 涉及文件

- `app/src/main/java/com/toolbox/allinone/media/AudioTechnicalInfoReader.kt`（新增）
- `app/src/main/java/com/toolbox/allinone/media/MediaModels.kt`
- `app/src/main/java/com/toolbox/allinone/media/MediaPlayerScreen.kt`
- `app/src/main/java/com/toolbox/allinone/media/MediaMiniPlayer.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicPlaybackController.kt`
- `app/src/main/java/com/toolbox/allinone/domain/MediaRepository.kt`
- `app/src/main/java/com/toolbox/allinone/data/media/MediaPlaybackRepository.kt`
- `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt`
- `app/build.gradle.kts`
- `README.md`、`docs/release/RELEASE_NOTES_v2.3.md`、`CHANGELOG_v2.3.md`

## 验证与边界

- 运行 `python3 tools/qf_quality_gate.py`：XML 160/160，Kotlin 532 文件扫描，路由/资源错误 0，警告 0；保留既有 `style/Theme.ToolboxApp` 多限定符重复错误 1 条（与 R221 相同，不是本轮新增）。
- 按要求未执行 Gradle 编译、未构建 APK、未做真机验证；本报告不声称编译通过或设备验收通过。
- 在线流无法读取真实码率/采样率/声道/位深是平台限制，面板明确显示“在线流未返回”，不伪造数据。
- 位深取决于容器/编码器是否在 `MediaFormat` 中暴露；缺失显示“—”。码率缺失时按文件大小与时长给出估算并标注“估算”。
- 链接有效期只解析常见数字型查询参数；加密签名/ISO 时间字符串不解析，显示“未返回有效期”。
- 标签编辑、封面替换、专辑艺术家等写回文件未实现；当前仅展示读取结果。
