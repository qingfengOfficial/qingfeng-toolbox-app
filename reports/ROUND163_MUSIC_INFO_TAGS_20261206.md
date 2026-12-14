# Round163 音乐平台信息标签统一

日期：2026-12-06  
版本：2.6.9 / versionCode 37  
状态：源码修改完成，未编译、未实机验证

## 这轮修什么

音乐模块的歌曲信息不是直接展示接口 JSON，而是先适配成统一的 `OnlineSong`，再由发现页、搜索页、收藏页和播放页展示。统一字段里最关键的是：

- `platformTag`：平台标，网易云 / QQ / 酷狗 / 酷我 / 咪咕；
- `qualityTag`：音质标，母带 / SQ / HQ；
- `detailText`：专辑、歌手、歌单的补充说明。

这轮不是加新入口，而是修“同一首歌在不同入口显示不一致”的问题。

## 已落地修改

### 1. 新增统一音质口径

新增 `MusicQuality.kt`：

- `musicQualityTagForBr(br)`：
  - `>= 1,000,000` → 母带
  - `>= 900,000` → SQ
  - `>= 192,000` → HQ
  - 其余 → 空字符串，不显示角标
- `musicQualityTagForVariants(variants)`：
  - `flac24bit` → 母带
  - `flac` → SQ
  - `320k` → HQ
  - 128k / 未知 → 空

空字符串在列表里会被直接隐藏，不再用“自动音质”冒充实际音质。

### 2. 网易云代理入口

`MusicApiClient` 的以下入口补 `platformTag = "网易云"`：

- 代理搜索 `/search`
- 代理榜单 `/toplist/detail`
- 代理歌单详情 `/playlist/detail`

有 `br/bri` 时同时补 `qualityTag`；没有就留空。

### 3. 网易云直连入口

`NcmDirectClient` 的以下入口补平台标和音质标：

- `searchGet`
- `toplistGet`
- `playlistDetailGet`
- `search`（weapi）
- `toplist`（weapi）
- `playlistDetail`（weapi）

新增 `JSONObject.musicBr()`，兼容 `br` / `bri` 两种码率字段。

### 4. LX 多源入口

`LxMusicResolver.LxSearchItem.toOnlineSong()` 现在会从 `qualityTypes` 推导音质标：

- QQ 搜索的 `size_128mp3` / `size_320mp3` / `size_flac` / `size_hires`
- 酷狗搜索的 128k / 320k / flac / flac24bit

平台标仍按 `kg/tx/wy/kw/mg` 映射为酷狗 / QQ / 网易云 / 酷我 / 咪咕；聚合结果的 `kg/tx` 会显示为“酷狗/QQ”。

### 5. 播放页不再显示伪音质

`MediaPlayerScreen` 的在线标签区只展示 `state.playbackQuality`：

- 有实际取链音质 → 显示对应角标；
- 没有记录 → 不显示音质 chip；
- 歌曲信息面板的未知状态由“自动音质 / 未记录”改为“音质未记录”。

用户偏好仍然只影响取链，不再被当成实际播放音质展示。

## 改动文件

- `app/src/main/java/com/toolbox/allinone/media/MusicQuality.kt`（新增）
- `app/src/main/java/com/toolbox/allinone/media/MusicApiClient.kt`
- `app/src/main/java/com/toolbox/allinone/media/NcmDirectClient.kt`
- `app/src/main/java/com/toolbox/allinone/media/MediaPlayerScreen.kt`
- `app/build.gradle.kts`
- `CHANGELOG_v2.3.md`

## 验证状态

- 对所有改动 Kotlin 文件做了括号/圆括号/方括号平衡检查，全部通过；
- 没有运行 Gradle、没有生成 APK、没有实机回归；
- 本机 4GB 内存此前多次 `OutOfMemoryError`，编译继续由用户本地执行。

## 仍存在的边界

- 酷我搜索接口没有稳定的码率字段，因此酷我结果可能只显示平台标、不显示音质标；
- 账号中心的部分网易云歌单曲目模型没有 `br` 字段，无法在不改账号接口模型的前提下补音质；
- 旧版本已经缓存的发现页/收藏数据如果 `qualityTag` 为空，要重新搜索或重新收藏后才会补齐；
- `qualityTag` 的“母带/SQ/HQ”是展示分级，不等同于实际文件码率审计。
