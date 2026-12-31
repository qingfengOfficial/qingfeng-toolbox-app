# 清风工具箱 v2.6 · R98 变更记录（2026-12-25）

## 主题：参考 Voyage 1.1.5 `music_status_*`（25 条）落地「状态栏歌词」与播放状态文案

### 新增
- `app/src/main/java/com/toolbox/allinone/media/MusicStatus.kt`
  - `MusicStatusText`：25 条 `music_status_*` 中文文案逐字（播放失败 / 未选用音源 / 状态栏歌词 / 包含专辑名称 / 投放时显示 / 已连接，接口版本 %1$d / 隐藏制作信息 / 显示状态栏歌词 / 跟随歌词偏移 / 逐字歌词 / 未检测到 SuperLyric / 状态栏偏移 / SuperLyric 版本过低… / 重新检测 / 恢复状态栏歌词的默认设置？ / 内容 / SuperLyric 服务 / 正在显示 / 无歌词时显示歌名 / 需要 Android 8.0 及以上版本 / 网络连接失败 / 暂无可用音源 / 插件不可用 / YouTube 拒绝播放 / 连不上 YouTube），另加自有操作文案。
  - `MusicStatusErrorKind` + `MusicStatusRules.errorText`：7 类播放状态错误文案统一映射。
  - `MusicStatusSettings` + `MusicStatusRules`：设置清洗（偏移 ±40dp、步进 4）；`isCreditLine` 识别作词/作曲/编曲/制作/混音/母带/Lyricist/Composer/OP/SP 等；`displayLineIndex` 隐藏制作信息时跳过制作行；`displayLineText` 逐字歌词按 `LyricWord.startMs` 取已唱前缀（无逐字时间回退整行）；`statusBarText` 应用开关、投放开关、歌词偏移与歌名回退；`notificationTitle` 可选追加专辑名；`offsetLabel`。
- `app/src/main/java/com/toolbox/allinone/media/MusicStatusStore.kt`：`qf_music_status` 本机持久化（9 个键）与恢复默认。
- `app/src/main/java/com/toolbox/allinone/media/MusicStatusController.kt`
  - `SuperLyricProbeStatus` / `SuperLyricProbe` / `probeSuperLyric`：API 26 以下提示不支持；用 `ServiceManager` 反射只读探测 `super_lyric.v4`（已连接，接口版本 4）与旧 `super_lyric` / 已安装 `com.hchen.superlyric`（版本过低）；否则未检测到。**不新增 AIDL/依赖，不绑定、不向第三方服务发布歌词**。
  - `applySettings` / `resetSettings`：保存设置并立即刷新状态栏通知，开启时后台补取当前歌曲歌词。
  - `MusicStatusLyricRuntime`：内存保存当前歌曲歌词；按 URL 反查歌曲 ID，读 `MusicLyricsCache` 或 `lyricDetailedAny` 并 `parseMerged` 合并；歌词页加载时同步。
  - `MusicStatusNotifier`：独立常驻通知（通道 `music_status_lyric`，ID 1002，小图标 `ic_notify_music`，点击跳播放页），签名不变时跳过 `notify`；关闭/无内容时取消并更新 `isShowing`。
- `app/src/main/java/com/toolbox/allinone/media/MusicStatusSheet.kt`：SuperLyric 服务状态卡与「重新检测」、「内容」7 个开关（显示状态栏歌词 / 包含专辑名称 / 投放时显示 / 隐藏制作信息 / 逐字歌词 / 跟随歌词偏移 / 无歌词时显示歌名）、状态栏偏移步进、恢复默认确认对话框、「正在显示」标记、关闭。

### 接线
- `data/media/MediaPlaybackRepository.kt`：`publish()` 每 500ms tick 调用 `MusicStatusNotifier.update`，切歌时后台 `MusicStatusLyricRuntime.loadForTrack`。
- `media/MediaPlayerScreen.kt`：歌词页拿到歌词后同步到 `MusicStatusLyricRuntime`。
- `media/MusicMineScreen.kt`：「你的音乐」新增「状态栏歌词」入口并挂载面板。

### 公告 / 文档
- `core/AppVersion.kt`：`ANNOUNCEMENT_BODY_2026_12_25_R98` + 公告 `v2_6_music_status_lyrics_r98_2026_12_25`（位于 R97 之上）。
- `ui/screens/OpenSourceScreen.kt`：新增 R98 分组并置顶。
- `README.md`：标题更新 R98，新增 R98 条目与文档链接。

### 边界与未做
- 不新增工具（工具中心仍 125 项）、不新增依赖 / 权限 / Service / 资产；版本仍为 2.6 / versionCode 26。
- SuperLyric 仅只读探测服务，不引入 `SuperLyricApi` 依赖或 AIDL，不向 SuperLyric 应用发布歌词；「已连接，接口版本」依据 `super_lyric.v4` 服务名，不调用 `getApiVersion`。
- 「状态栏偏移」仅保存并回显，Android 通知无法调整状态栏垂直位置。
- 「投放时显示」仅保存开关，当前无投放/投屏状态检测，运行时按非投放处理。
- 「逐字歌词」对含 `words` 的 YRC/QRC 行按逐字时间取已唱前缀，普通 LRC 回退整行；通知每 500ms tick 更新，非逐帧动画。
- 7 条播放错误文案以 `MusicStatusText` / `MusicStatusRules.errorText` 统一映射，本轮不改变既有播放错误提示链路。
- 本轮**未运行 Gradle 编译 / 测试 / 打包**，静态核对（`tools/test_round328_music_status.py`）不能替代编译与真机验收。
