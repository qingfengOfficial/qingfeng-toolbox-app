# 清风工具箱 v2.6 · R96 变更记录（2026-12-25）

## 主题：参考 Voyage 1.1.5 `music_import_*`（16 条）落地「导入歌单」

### 新增
- `app/src/main/java/com/toolbox/allinone/media/MusicImport.kt`
  - `MusicImportText`：逐字保留 16 条 `music_import_*` 中文文案（导入其他歌单 / 自动识别 / 导入歌单 / 暂不支持此类溪语歌单链接，请使用歌单编号 / 未能识别该链接 / 歌单不存在或未公开 / 请选择歌单所在平台 / 分享链接或歌单编号 / 打开歌单 / 粘贴 / 平台 / 已获取 %1$d / %2$d 首 / 识别歌单 / 正在识别 / 导入歌单 / 更新歌单），并补自有面板文案（关闭 / 已导入歌单 / 已导入 / 已更新 / 删除 / 已删除 / 未找到可播放音源 / 播放失败 / 正在准备播放 / 歌单为空 / 登录提示）。
  - `MusicImportPlatform`：网易云音乐 / QQ 音乐 / 酷我音乐 / 酷狗音乐 / 哔哩哔哩音频 / 汽水音乐 六平台；`MusicImportRules` 实现分享文本取 URL、域名识别平台、`? / & / #` 参数解析、各平台歌单 ID 提取、纯编号与错误文案。
- `app/src/main/java/com/toolbox/allinone/media/MusicImportRepository.kt`
  - `MusicImportStore`：`qf_music_imports` 本机保存（最多 30 个歌单 × 每个 500 首，按平台+ID 更新并置顶）。
  - `MusicImportRepository.fetch`：网易云走 `MusicApiClient.playlistDetailPageAny` 公开歌单；其他平台复用 `MusicAccountRepository` 的登录态与桥接歌单/曲目读取；进度回调 `已获取 x / y 首`，错误统一为「歌单不存在或未公开」。
  - `resolvePlayable`：先 `rememberAccountTrack`（支持网易云/QQ 原生 ID），否则按标题+歌手归一化搜索匹配；无结果返回「未找到可播放音源」。
- `app/src/main/java/com/toolbox/allinone/media/MusicImportSheet.kt`：平台筛选（自动 + 6 平台）、输入/粘贴/识别/进度/错误、结果卡导入/更新/打开、已导入列表、详情 `LazyColumn` 点曲播放、导入其他歌单、删除、关闭。

### 接线
- `media/PlaylistScreen.kt`：「我的歌单」操作栏新增「导入歌单」按钮并挂载 `MusicImportSheet`。
- `media/MusicMineScreen.kt`：「你的音乐」新增「导入歌单」入口并挂载面板。

### 公告 / 文档
- `core/AppVersion.kt`：新增 `ANNOUNCEMENT_BODY_2026_12_25_R96` 与公告 `v2_6_music_import_r96_2026_12_25`（位于 R95 之上）。
- `ui/screens/OpenSourceScreen.kt`：新增 R96 分组并置顶。
- `README.md`：标题更新 R96，新增 R96 条目与文档链接。

### 边界与未做
- 不新增工具（工具中心仍 125 项）、不新增依赖 / 权限 / Service / 资产；版本仍为 2.6 / versionCode 26。
- 网易云公开歌单免登录；其余平台需先登录并配置可信账号桥接，未登录/未公开统一提示「歌单不存在或未公开」。
- 短链（如 163cn.tv、c6.y.qq.com）不做网络跳转解析，提示「未能识别该链接」；酷狗不支持的分享链接提示「暂不支持此类溪语歌单链接，请使用歌单编号」，可改填编号。
- 网易云单次取前 200 首（`playlistDetailPageAny(id, 200)`），其它平台读取桥接返回曲目，存储统一上限 500 首；导入歌单保存在独立本机列表，不写入本地歌单 URI 列表；打开后按单曲点击播放，不做整单队列预取。
- 本轮**未运行 Gradle 编译 / 测试 / 打包**，仅完成源码静态核对（`tools/test_round326_music_import.py`）与文案/接线/括号配平检查，不能替代编译与真机验收。
