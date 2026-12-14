# Round173：在线影视（公版片库 + IPTV 直播）

日期：2026-12-06  
版本：2.8.1 / versionCode 44（源码，未编译 APK）  
状态：源码已写入；数据模型、仓库、页面和播放器完成本地 Kotlin/Compose 编译检查；路由与工具入口已静态接入；未运行 Gradle 全工程编译、未出 APK、未真机验收

## 1. 范围与边界

本轮新增独立的「在线影视」模块，不改造已有 3953 行的 `VideoCenterScreen.kt`，避免影响本地片库、Jellyfin/Emby/Plex 和直链播放。

- 内置片库只检索 Internet Archive 上带公版或 Creative Commons `licenseurl` 标注的条目。
- 播放前再次读取条目 metadata 核验许可；许可不明确则阻止播放。
- IPTV 只提供播放器和管理器，不内置任何直播源、盗版影视源或绕过付费平台的解析接口。
- 用户可导入自己有权访问的 M3U / M3U8 文本、URL 或本地文件。

## 2. 页面与交互

入口：工具中心 → 媒体 →「在线影视」，路由 `online_cinema`。

三个页签：

1. 公版片库
   - 四个分类：电影、动画、纪录片、剧集。
   - 搜索公版片名；首次进入自动加载第一页，每页 24 条。
   - 2 列海报网格；星标收藏；点击后先解析可播放 MP4，再进入独立播放器。
2. IPTV 直播
   - URL 导入、粘贴 M3U 文本、本地文件导入。
   - 片单列表、频道数、来源地址、删除片单。
   - 频道搜索、分组筛选、只看收藏。
   - 每个频道可单独做线路探测，显示 HTTP 状态、是否 HLS、响应延迟。
3. 我的收藏
   - 收藏影片网格；收藏频道列表；均可直接播放或取消收藏。

独立播放器：路由 `online_cinema_play`，使用 Media3 ExoPlayer，支持 HLS/DASH/MP4、全屏、返回键退出全屏、缓冲提示、错误重试和 LIVE 标识。

## 3. 数据与解析

- `CinemaFilm`、`CinemaPlayback`、`IptvChannel`、`IptvPlaylist`、`IptvProbe` 为纯 Kotlin 数据模型。
- `CinemaFavoriteStore`：SharedPreferences `qf_online_cinema_v1`，key `film_favorites`，最多 200 部。
- `IptvStore`：同一 prefs，keys `iptv_playlists` / `iptv_favorites`；最多 5 个片单、每片单最多 3000 频道；频道 id 使用 `playlistId:channelId`，避免不同片单同 URL 冲突。
- M3U 解析支持 `#EXTINF` 的 `tvg-id`、`tvg-name`、`tvg-logo`、`group-title`，支持 `#EXTGRP`，按 URL 去重，只接受 http/https。
- 播放列表下载上限 8 MB、超时 15 秒；本地导入也限制 8 MB。
- 线路探测使用 `Range: bytes=0-2047`，最多读取 2 KB，判断 HTTP 状态、HLS 头和内容类型。

## 4. 接入文件

新增：

- `app/src/main/java/com/toolbox/allinone/media/onlinecinema/OnlineCinemaModels.kt`
- `.../media/onlinecinema/OnlineCinemaRepository.kt`
- `.../media/onlinecinema/OnlineCinemaScreen.kt`
- `.../media/onlinecinema/OnlineCinemaPlayerScreen.kt`

修改：

- `ui/QfRoutes.kt`：新增 `ONLINE_CINEMA`、`ONLINE_CINEMA_PLAY`。
- `ui/MainScreen.kt`：注册列表页和播放器路由；播放器参数使用 Base64 URL-safe token，避免 URL 中的 `?`、`&`、`%` 污染导航 query。
- `ui/screens/ToolsScreen.kt`：新增「在线影视」入口。
- `app/build.gradle.kts`、`core/AppVersion.kt`：升级到 2.8.1 / 44。

## 5. 验证

已做：

- `OnlineCinemaModels.kt`、`OnlineCinemaRepository.kt`、`OnlineCinemaScreen.kt`、`OnlineCinemaPlayerScreen.kt` 使用 Kotlin 2.4.21 + Android 36 `android.jar` + 工程 Compose 依赖做编译检查。
- 页面仅剩 `ArrowBack`、`TabRow`、`PlaylistPlay` 的弃用警告，无编译错误。
- `MainScreen.kt` 新路由代码与 `ToolsScreen.kt` 新入口已做静态检查；由于现有 `app/build` 的 classes.jar 是旧轮次产物，未用它单独验证整份 MainScreen。
- Base64 路由 token、频道探测状态、首次自动加载、分类切换重新加载均已写入。

未做 / 限制：

- 未运行 Gradle 全工程 assemble，未生成 APK。
- 未真机验证 Internet Archive 网络可达性、许可证字段差异、MP4 编码兼容性。
- 公版片库依赖 Archive 的 `licenseurl` 标注，片源数量有限，不能替代商业影视平台。
- IPTV 只验证播放列表语法和 HTTP 可达性，不保证频道长期有效；HLS 加密、DRM、需要特定请求头的源可能无法播放。
- 暂未实现 EPG 节目单、频道分组图标墙、多线路自动切换和短剧模块；这些是后续可继续移植的部分。

## 6. 下一步

1. 真机验收公版片库搜索、播放和全屏返回。
2. 用真实 M3U 片单验证 3000 频道上限、编码、重定向和 HLS 播放。
3. 视需要补 EPG、频道健康定时检测、最近播放和多线路备选。
