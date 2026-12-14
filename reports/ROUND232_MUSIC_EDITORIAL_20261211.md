# ROUND 232 · 音乐编辑化展示与网易云信息补全（2026-12-11）

## 目标
- 排行榜封面必须显示；
- 发现页/榜单页/歌单详情重新排版；
- 补齐每日推荐、歌单、榜单元数据；
- 把网易云 API 能返回的封面、作者、简介、标签、播放/收藏/评论/分享、更新时间、曲目等信息展示出来。

## API 实测（2026-12-11，直连 music.163.com，游客 Cookie）
- `GET /api/toplist`：65 个榜单，`coverImgUrl`、`playCount`、`updateFrequency`、`updateTime`、`ToplistType` 均存在；前四榜封面为 HTTPS。
- `GET /api/playlist/detail?id=19723756`：返回 `result`，含 100 首 `tracks`、`coverImgUrl`、`creator`、`tags`、`playCount/subscribedCount/shareCount/commentCount`、`updateTime/createTime`、`highQuality`。
- `GET /api/v6/playlist/detail?id=19723756`：`playlist.tracks` 仅 10 首预览，`trackIds` 100 个，因此详情页必须旧接口优先。
- `GET /api/v3/discovery/recommend/songs`：游客可返回 `data.dailySongs` 38 首、`al.picUrl`、`recommendReasons`。
- 所有 `http://` / 协议相对封面统一升级 HTTPS 并作为缓存 key。

## 代码改动
- 新增 `MusicImageUrls.kt`：封面 URL 归一化。
- 新增 `MusicPlaylistParsing.kt`：统一歌单解析 + 每日推荐日期。
- `MusicApiClient.kt`：扩展 `OnlineSong`、`OnlinePlaylist`、`NcmToplistInfo`，新增 `MusicDailyRecommendation`、`MusicPlaylistDetail`；新增 `dailyRecommendationsAny`、`playlistInfoAny`、`playlistDetailPageAny`；修正代理歌单封面 fallback 与 result 形态。
- `NcmDirectClient.kt`：旧版 playlist 接口优先，避免 v6 只取 10 首；新增每日推荐与歌单元数据；修复推荐歌单误用作者头像；封面全部归一化。
- `MusicDiscoverScreen.kt`：每日推荐独立加载；新增每日推荐横滑区（日期/理由/歌曲）；Voyage 排行榜改为 152dp 大封面 + 播放量/更新频率/日期；新增“全部榜单”入口；播放 hero 优先每日推荐。
- `MusicEditorialUi.kt`（新增）：每日推荐、排行榜大卡、歌单详情 hero、通用歌曲行；详情 hero 展示封面、作者头像/昵称、简介、标签/官方/高品质、播放/收藏/评论/分享/曲目、创建/更新时间。
- `OnlinePlaylistScreenHost.kt`：改为一次拉取元数据 + 200 首曲目；顶部标题使用歌单名；新增详情 hero；歌曲行补音质/平台。
- `MusicCatalogScreens.kt`：榜单目录封面 88dp + 官方角标 + 播放量/更新频率/日期；每日推荐分类改为真实每日歌曲列表；歌单卡补作者。
- `MusicDiscoverCache.kt`：缓存版本升级 v2，旧空封面缓存失效；持久化新增歌单/榜单字段。
- 修复 `ReaderBookSourceRepository.kt` 中 `bookUrl` 被同名参数遮蔽导致的编译错误（`this.bookUrl = infoUrl`）。

## 验证
- `./gradlew :app:compileDebugKotlin --offline --no-daemon`：BUILD SUCCESSFUL（JDK 17.0.21.1，堆 2560m）。
- 未打 APK、未上机；排行榜/每日推荐/歌单详情仍需真机确认图片加载与取链。

## 追加修复（同日）
- Voyage 推荐页同时显示 `MusicVoyagePlaylistShelf` 与 Material 歌单列表造成重复，已对 channel 0 隐藏后者。
- 每日推荐请求改为与热歌/新歌同时启动，少等一个 RTT。
- `MusicVoyageHero` 支持 eyebrow/supportingText，每日推荐直接显示 API 的推荐理由；非每日时显示今日热歌。
- 每日推荐歌曲行显示 `recommendReasons` 理由。
- 缓存读取时再次归一化封面 URL，避免旧缓存残留 HTTP 封面。
- 歌单详情曲目行补音质/平台标签；榜单卡补更新时间。
