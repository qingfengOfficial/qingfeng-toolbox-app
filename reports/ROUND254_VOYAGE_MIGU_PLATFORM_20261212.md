# Round254 — Voyage 接口勘察与咪咕搜索平台接入（2026-12-12）

## 1. Voyage APK 的在线音乐接口结论

- APK：`voyage-release-1.0.17-alpha.01-arm64-v8a.apk`（149,965,103 B，SHA-256 `b613a36e7a061969015f3e74e97379d2ae9bbda7a9ad5ad7b37cfed6944e5593`）。
- 解包：`/tmp/voyage_apk`；jadx 1.5.1 单 dex 反编译输出 `/tmp/voyage_dec2`。
- `com.chuanyi.voyage.onlinemusic.MusicNetwork`：在线音乐核心由 `MusicNative.INSTANCE.execute(op, json, MusicTransport, ticket)` JNI 执行，`OnlineMusicEntitlement` 做授权校验。**不是纯 HTTP 搜索/取链接口，不能直接复制。**
- `MusicStreams`：使用 `voyagemusic://host/id?quality=` 自定义音源，交给 JNI 解析。
- `MusicNetease`：`interface.music.163.com/api/music/audio/match` 是听歌识曲，不是歌曲搜索。
- `jayradio/*Provider`：QQ/酷狗/酷我/网易云/B 站 Provider 面向 **周杰伦 MV/JayRadio**，不是通用歌曲搜索。
- `libvoyagemusic.so` 字符串可见 QQ `music.search.SearchCgiService`、`DoSearchForQQMusicLite`、`/eapi/search/song/list/page`；酷狗 `complexsearch.kugou.com`；酷我 `luna/pc/search/track`；咪咕 `migu.cn`；网易云 `/eapi/`。这些是 native wire protocol 的线索，签名/票据仍由 JNI 完成。
- 许可 `assets/licenses/online-music.txt`：wire protocol 改编自 **music.js 2.3.4（墨澜聚合音源，白姬9527，MIT）**，歌词参照 Lyrico，指纹来自 shazamio-core，网易云识别来自 NeteaseCloudMusicApiEnhanced。项目继续保留 Molan MIT 许可与 NOTICE。

## 2. 咪咕接口实测

### 搜索（可用）

```
GET https://c.musicapp.migu.cn/v1.0/content/search_all.do
  ?text=<关键词>&pageNo=1&pageSize=20&isCopyright=1&sort=1
  &searchSwitch={"song":1,"album":0,"singer":0,"tagSong":1,"mvSong":0,"bestShow":1}
Headers:
  User-Agent: 微信 iPhone UA
  Referer: https://servicewechat.com/
  channel: 0140210
```

- 返回 `songResultData.result[]`，字段含 `name`、`singers[].name`、`albums[].name/id`、`copyrightId`、`contentId`、`lyricUrl`、`imgItems[].img`、`rateFormats[]`（LQ/PQ/HQ/SQ/ZQ，含 size/formatType）。
- **单页最多 20 条**；`pageNo=2/3` 可继续取，实测第 1/2/3 页各有 20 条且内容不同。

### 取链（不可直接使用）

- `https://app.c.nf.migu.cn/strategy/listen-url/v2.4` → `201007 请求失败`（补 `resourceType` 后仍失败）。
- `https://app.c.nf.migu.cn/MIGUM2.0/strategy/listen-url/v2.2` → `870001 内部错误`。
- `https://music.migu.cn/v3/api/music/audioPlayer/getPlayInfo` → 前端 HTML。
- Molan 2.3.0 的 8 个咪咕后端：星海主/备、lerd、GDStudio、Migu直接源、Migu API、星海后端、长青直链；实测 `yy.zddyr.top` DNS 失败、`zrcdy` 410、`gdstudio` 400、`xinghai` 503、`lerd` 429、`haitangw` 404，均不可依赖。
- 结论：咪咕直链在 Voyage 里由 JNI + 授权票据完成，公开 HTTP 端点当前不可复刻。

## 3. 本轮代码改动

### 3.1 新平台：咪咕音乐（migu）

- `MusicSourceStore.SearchPlatform` 新增 `MIGU("migu", "咪咕音乐", "咪咕搜索 · 同曲播放")`，所有平台下拉/音源工作台自动出现。
- `MusicSourceStore.platformSearchApi` 增加 `/search?...&platform=migu` 分支。

### 3.2 搜索与目录

`LxMusicResolver.kt`：
- `sourcePlatform` 增加 `mg/migu -> Platform.MIGU`；`Platform` 枚举增加 `MIGU`。
- 新增 `searchMigu(keywords, limit)`：按 20 条/页翻页，最多 5 页/100 条，按 `copyrightId` 去重；解决“单页只有 20 条、列表划一下就没了”。
- 新增 `searchMiguPage`：解析 `songResultData.result`，映射：
  - `title=name`、`artist=singers`、`album=albums[0].name`、`cover=imgItems` 最大图；
  - `songmid/sourceSongId/copyrightId=copyrightId`，`albumId=albums[0].id`，`lrcUrl=lyricUrl`；
  - `qualityTypes` 由 `rateFormats` 映射：LQ→128k、PQ/HQ→320k、SQ→flac、ZQ/ZQ24/ZQ32→flac24bit，保留 size。
- `searchByPlatform` 增加 `"migu"/"mg"` 分支；聚合搜索加入咪咕并发（第 5 路），合并去重。
- `discoverRanking` 增加 `"migu"/"mg" -> searchMigu(keyword, limit)`；热搜增加 `hotKeywordsMigu`。
- `LxRuntime.sourceIdForSearchPlatform` 增加 `MIGU -> listOf("mg","migu")`，启用 Molan 脚本时可把咪咕条目交给 `mg` 源取链（若脚本后端可用）。

### 3.3 平台内容隔离

`MusicApiClient.kt`：
- `searchAny` 的 JS 多源搜索只允许 `AGGREGATE`；单平台不再被任意启用脚本的结果顶掉。
- `searchAny` 增加 `MIGU -> "migu"`；咪咕真实结果为空时**直接返回空**，不落到网易云直连，避免“选咪咕显示网易云”。
- `discoverHotAny`/`discoverNewAny` 把 Migu 与 QQ/酷狗/酷我并列：先平台榜/搜索，空结果只回退本平台搜索。
- `rankingForCurrentPlatform` 的 `setOf("qq","kugou","kuwo")` 扩为含 `"migu"`。
- `hotSearchAny` 增加 `MIGU -> hotKeywordsMigu`。
- 聚合热歌/新歌竞速从 3 路扩为 4 路（QQ/酷我/网易云/咪咕）。

### 3.4 UI 信息补足

- 发现页搜索平台的 DropdownMenuItem 改为“平台名 + 能力说明”两行，例如咪咕显示“咪咕搜索 · 同曲播放”。
- 独立搜索页平台菜单同样显示 `hint`。
- 音源工作台新增“当前平台能力”卡片：按所选平台说明搜索、榜单、歌单/目录与取链边界；咪咕明确写“公开取链受限，播放自动同曲匹配，播放器标注实际音源”。
- 现有平台空态/目录能力说明已覆盖：非网易云/聚合不支持专辑/歌手/歌单目录；咪咕为单曲搜索。

## 4. 播放边界（必须明确）

- 咪咕本轮只接入**搜索/目录**，没有可用的公开直链。
- 点击咪咕歌曲时，`MusicPlaybackResolver` 仍会：
  1. 尝试 JS 源（若启用 Molan 且 mg 后端可用）；
  2. 失败后按标题+歌手跨平台匹配 QQ/酷我/酷狗/网易云，探测可播链接；
  3. 播放器 `playbackSource` 会显示**实际命中的音源**，不标成“咪咕直链”；`sourceLinkNote` 会加“咪咕目录 · 同曲匹配”前缀。
- 因此热门歌曲通常可播放；咪咕独占曲目可能无法播放，这是接口边界，不是搜索列表造假。

## 5. 验证

- 命令：
  `JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2 PATH=$JAVA_HOME/bin:$PATH ./gradlew :app:compileDebugKotlin --offline --no-daemon --console=plain -Dorg.gradle.jvmargs="-Xmx2560m -XX:MaxMetaspaceSize=640m -XX:ReservedCodeCacheSize=256m -XX:+UseSerialGC"`
- 结果：**BUILD SUCCESSFUL in 2m 55s**（最近一次含分页、平台菜单、平台能力卡与咪咕同曲播放标注）。
- 仅编译，未执行 `assembleDebug`、Lint、单元测试、模拟器/真机安装。
- 咪咕搜索用 Python 实测：关键词“热歌”第 1/2/3 页各 20 条；未在 Android 真机跑 UI。

## 6. 下一步

1. 真机验证：切到咪咕，搜索“晴天”，确认列表 20/40/60 条、封面/歌手/专辑/音质角标、点击播放的实际音源标注。
2. 若 Molan mg 后端全部失效，可在播放器对咪咕条目显示“该曲暂无可用直链，已尝试同曲匹配”的明确提示，而不是只转圈。
3. 继续评估 Voyage `libvoyagemusic.so` 的 JNI 协议是否能在许可范围内以独立 native 模块复用；不复用其授权票据/闭源资源。
