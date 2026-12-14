# Round74 音乐成熟源码适配与信息架构整改报告

日期：2026-11-03  
基线：清风工具箱 v2.2 Round73  
参考源码：用户上传的 `MeloX-main.zip`（GitHub `youshen2/MeloX` main 快照）

## 1. 本轮结论

本轮实际对照 MeloX 的音乐模型、Netease API、搜索发现、专辑/歌手详情和榜单页面进行 Android Kotlin/Compose 适配。不是把 Swift 文件直接加入 Android 构建，也没有声称把 MeloX 的播放器内核移植到 Android。

MeloX 上传 ZIP 核验：1,399 个条目，其中 981 个 Swift 文件；未发现 Kotlin 文件、Gradle 工程或 `AndroidManifest.xml`。项目是 Apple 平台 SwiftUI 工程。适合 Android 移植的是平台无关的业务模型、接口组织方式和页面信息结构；SwiftUI、AVFoundation、Apple Widget/Core ML 等实现不作为 Android 运行时代码。

本轮针对用户问的三个方向，实际完成情况：

- **音源链路：部分加强，不是上游源码移植。** Round72 已对清风现有 LX QuickJS transport 用 OkHttp 4.12.0 加固；Round74 将 resolver 的统一回退预算、URL 探测 TTL 和探测 deadline 改为 `SystemClock.elapsedRealtime()`，防止系统时间回拨/跳变造成预算和缓存判断异常。多层 JS/native/跨平台匹配链仍是清风原有实现。MeloX 自身主要通过网易云 API 工作，并不是多平台 LX JS 音源链，因此不把其 API 层误报成多源取链引擎。
- **音乐信息/搜索页面：已完成核心适配。** 独立搜索页现在将单曲 `OnlineSong` 与目录 `MusicCatalogEntry` 分开持有；目录结果包含专辑、歌手和歌单的封面、名称、艺人/创建者、曲目数/播放数等信息。专辑与歌手有各自详情页，目录实体不能进入播放队列。
- **排行榜：已完成目录分组和歌手榜适配。** 解析保留有 `ToplistType` 的官方榜以及没有该字段的全球/特色榜；页面分区展示，并加入 `/toplist/artist` 歌手榜入口。歌曲分类榜仍跟随当前可用平台；官方全量目录和歌手榜明确标注来自网易云目录，不冒充各个平台的统一官方榜。

## 2. MeloX 参考文件与 Android 改造映射

上游参考文件保存在 `third_party/MeloX-reference/MeloX/`，并保留 MeloX GPL-3.0 LICENSE：

| MeloX 上游文件 | 清风工具箱 Android 对应 | 本轮适配内容 |
|---|---|---|
| `Core/Models/Music/MusicModels.swift` | `MusicApiClient.kt` | Song 与 Album/Artist/Playlist 目录数据区分；强类型 `MusicCatalogEntry` |
| `Core/Networking/NeteaseAPI.swift` | `MusicApiClient.kt`、`NcmDirectClient.kt` | 专辑、歌手、榜单、歌手榜接口组织与兼容 API 映射 |
| `Features/Search/SearchDiscoveryView.swift` | `MusicSearchScreen.kt`、`MusicDiscoverScreen.kt` | 搜索类型分流、结果元数据、按实体路由 |
| `Features/Album/AlbumDetailView.swift` | `MusicCatalogDetailScreen.kt` | 专辑封面、艺人、说明、曲目列表和播放入口 |
| `Features/Artist/ArtistDetailView.swift` | `MusicCatalogDetailScreen.kt` | 歌手简介、热门歌曲、专辑作品、相关艺人跳转 |
| `Features/Toplists/ToplistsView.swift` | `MusicCatalogScreens.kt`、`NcmDirectClient.kt` | 官方榜与全球/特色榜分组、榜单元数据、歌手榜 |
| `Core/Playback/Queue/PlaybackSource.swift` | 仅完成模型评估 | 其 bitrate/format/buffer duration 结构尚未作为完整播放数据契约迁入 Media3 |

此前 Round73 已对照 `LyricParser.swift`、`LyricModels.swift`、`LyricVocalDurationEstimator.swift` 移植 LRC/YRC、多轨对齐与歌词时长估算，并接入播放位置持久化。Round74 没有重复生成歌词引擎。

## 3. 本轮代码修改

### 3.1 独立的目录搜索模型

文件：
- `app/src/main/java/com/toolbox/allinone/media/MusicApiClient.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicSearchScreen.kt`

增加 `searchCatalogAny(keywords, type, limit): List<MusicCatalogEntry>`。该方法只允许 Album/Artist/Playlist 类型，分别解析成 `MusicCatalogEntry`，不把这些实体返回为 `OnlineSong`。原有 `searchAny(keywords, type, ...)` 保留为发现页兼容入口，避免全工程一次性破坏旧调用方。

独立搜索页将 `results: List<OnlineSong>` 与 `catalogResults: List<MusicCatalogEntry>` 分开保存。单曲显示时长、播放全部和播放入口；目录行显示实体标签，点击后进入专辑、歌手或歌单详情。

### 3.2 专辑和歌手详情

文件：
- `app/src/main/java/com/toolbox/allinone/media/MusicCatalogDetailScreen.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicApiClient.kt`
- `app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt`

新增 `music_album/{catalogId}` 与 `music_artist/{catalogId}` 路由。专辑页读取专辑元信息、艺人、发布时间、曲目；歌手页读取艺人简介、别名、热门歌曲和专辑列表。只有详情数据中的真实曲目可触发播放；专辑/歌手目录实体本身不是播放项。

### 3.3 排行榜

文件：
- `app/src/main/java/com/toolbox/allinone/media/MusicCatalogScreens.kt`
- `app/src/main/java/com/toolbox/allinone/media/NcmDirectClient.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicApiClient.kt`

修复原榜单解析器将空 `ToplistType` 条目提前过滤的问题。新逻辑按类型字段分成“官方排行榜”和“全球与特色榜单”。榜单卡片展示更新时间/频率、曲目数、播放量、推荐文案/创建者。新增网易云歌手榜 `/api/toplist/artist`（代理模式为 `/toplist/artist`），点歌手可进入歌手主页。

### 3.4 发现页类型保护

文件：`app/src/main/java/com/toolbox/allinone/media/MusicDiscoverScreen.kt`

发现页原先也有专辑/歌手/歌单搜索切换，但结果列表始终显示“播放全部”和歌曲下载入口。本轮改为单曲才展示播放/下载；目录结果导航到实体详情页，并在切换搜索类型时清空旧结果、使过期请求失效。

### 3.5 取链计时可靠性

文件：
- `app/src/main/java/com/toolbox/allinone/media/MusicPlaybackResolver.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicUrlProbe.kt`

resolver 总预算截止时间、URL probe 缓存 TTL 及探测 deadline 使用单调时钟 `SystemClock.elapsedRealtime()`。墙上时钟变化不再延长或缩短这些相对时间窗口。

## 4. 当前音源链路真实状态（不能误报）

清风现有多层回退链继续保留：JS 多音源 → 已知平台原生取链 → 跨平台同曲匹配 → JS 兜底。Round72 的 LX JS bridge 网络请求已改为 OkHttp transport，并处理请求取消、重定向、跨域敏感头剥离、Host 级 Cookie、HTTPS 降级和响应体限制。

Round74 没有直接移植 LX Music Mobile 的 JS/TS 实现，因为本轮没有取得该项目 ZIP 的文件内容。当前 `MusicUrlProbe` 和部分原生 API 请求仍有 `HttpURLConnection` 路径，尚未完全统一网络请求层；`PlaybackSource.swift` 的 bitrate/format/缓冲区结构也只是审计参考，并未谎称已接入 Media3。下一次要做真正的 LX 上游源码移植，需要对照 LX JS 源协议、脚本签名、请求/响应模型与源切换行为逐文件核验。

## 5. 授权与分发注意事项

MeloX 上游 `LICENSE` 是 GPL-3.0。此次借鉴/移植到 Android 的文件标记 `SPDX-License-Identifier: GPL-3.0-only`，相关许可证全文在 `licenses/MeloX/GPL-3.0.txt`，上游参考源保存在 `third_party/MeloX-reference/`，来源登记在 `THIRD_PARTY_NOTICES.md`。

清风根目录原 `LICENSE` 是带非商业限制的自定义 Source-available 协议。该限制不能继续施加到 GPL 覆盖的衍生组合程序上；本轮没有擅自改写根许可证。因此，当前源码包可用于用户本地开发和编译，但**不代表组合 APK/源码公开分发的授权问题已经解决**。如果要按 GPL 分发整个组合工程，需要接受 GPL 允许下游商业再分发；如果坚持非商业限制，需要另行取得上游权利人的书面授权或重新划分不构成衍生作品的独立模块。非商业开发意图本身不能改变 GPL 条款。

LX Music Mobile 项目仓库虽标注 Apache-2.0，但上游 README 另有补充协议，补充条款优先处理冲突并含非商业性质要求。本轮未复制 LX 源码，避免在其补充协议适用范围尚未逐文件核定前与 GPL 组合。

## 6. 回归验证与编译状态

本轮运行的四组定向回归：

| 测试脚本 | 结果 |
|---|---:|
| `tools/test_round74_music_catalog_melox.py` | 27/27 通过 |
| `tools/test_round73_melox_lyrics.py` | 32/32 通过 |
| `tools/test_round72_lx_http_transport.py` | 13/13 通过 |
| `tools/test_round71_music_chain_lists.py` | 18/18 通过 |

以上为源码静态/行为断言测试，不等同于 Android 工程编译或真机验收。

尝试执行：`./gradlew :app:compileDebugKotlin --offline`。Gradle Wrapper 尚未缓存 Gradle 8.11.1，仍尝试下载 `https://mirrors.cloud.tencent.com/gradle/gradle-8.11.1-all.zip`，当前环境 DNS 返回 `UnknownHostException: mirrors.cloud.tencent.com`；同时 `ANDROID_HOME`、`ANDROID_SDK_ROOT` 未配置。因此未完成 `compileDebugKotlin`、APK 打包或真机回归。没有修改 Gradle 镜像源、Kotlin/Compose 版本或依赖版本。

## 7. 本轮明确未完成的事项

1. 尚未直接移植 LX Music Mobile 仓库 JS/TS 源码；本轮只加固清风现有 LX transport。
2. 尚未把 MeloX `PlaybackSource` 的完整音质/格式/缓冲模型接入 Media3 数据源。
3. 尚未将 `MusicUrlProbe` 与所有原生 API 请求统一到 OkHttp。
4. 排行榜与目录接口需要真实 API/网络环境验收；当前独立搜索页目录接口使用 NeteaseCloudMusicApi 兼容 API。
5. 未完成 Android Gradle 编译、APK 打包、真机连续播放与后台恢复测试。

