# Round185：苹果CMS 剧集/线路与跨接口聚合搜索

- 日期：2026-12-06
- 版本：v2.9.3 / versionCode 56
- 模块：清风影厅 / 视频中心
- 前置：Round183 加入苹果CMS V10 与首页接口信息；Round184 加入接口批量导入

## 1. opencode 审查结论

使用沙箱内 `opencode 1.19.6`（只读模式，`opencode/big-pickle`）审查 `src` 视频中心，并对照 Voyage 1.0.17-alpha.01 APK 的 `videosearch` 包。审查结论：

- 已有：CMS 类型、首页接口信息、播放页来源、批量导入。
- 缺口：跨接口聚合搜索、分页、源健康调度、HTML 规则源、离线队列、IPTV EPG/巡检/投屏、发现榜单、短剧竖屏。
- Voyage 侧对应类：`CmsPlayList`、`DlnaCast`、`HtmlSource`、`VodSearchEngine`、`VodHealth`、`VodOfflineManager`、`IptvEpg` 等。
- 明确不建议复制：Voyage 内置第三方片源列表、WebView 嗅探/自动解析、HlsAdStripper、DRM/付费/登录绕过、第三方弹幕抓取。

本轮按审查建议优先落地 P0 中的“剧集/线路”和“聚合搜索 + 分页 + 源健康”。

## 2. 本轮新增

### 2.1 苹果CMS 剧集与多线路

- 新增 `VideoCmsEpisode`、`VideoCmsLine` 与 `parseAppleCmsPlayLines()`。
- `vod_play_from` 用 `$$$` 拆分线路名；`vod_play_url` 用 `$$$` 拆分线路、`#` 拆分集数、`名称$地址` 读取集名。
- 最多 6 条线路、每线 500 集；只保留 HTTP(S) 直链，URL 最多 2048 字符。
- `VideoEntry` 增加 `cmsLines`、`cmsSeriesTitle`、`cmsLineName`、`year`、`area`、`remarks`、`sourceCount`。
- 搜索结果卡片显示“N 线 · M 集”；CMS 卡片点击先打开剧集详情，而不是直接播放第一条。

### 2.2 剧集详情与播放器选集

- 新增 `VideoCmsDetail.kt`：海报、年份/地区/备注、简介、线路 chips、4 列选集网格、“从第一集开始播放”。
- 播放页非全屏标题栏和全屏控制条新增“选集”入口。
- `playCmsEpisode()` 按当前线路生成完整 `playbackQueue`；上一集/下一集和“自动连播”沿用现有 Player 监听。
- 播放队列条目保留完整线路树，换集后仍可再次选集/换线。

### 2.3 跨接口聚合搜索

- 新增 `VideoSearchAggregator.kt`：
  - `searchVideoSources()` 使用 `supervisorScope + Semaphore(4)`，每源 12 秒超时。
  - 单源失败返回 `error`，不会取消其他源。
  - `mergeVideoSearchEntries()` 按“标题 + 年份”合并同片，保留剧集最全的条目，合并来源标签。
- 搜索页新增“聚合 N 个接口 / 当前来源”切换；聚合模式只覆盖视频接口，Jellyfin/Emby/Plex 仍在当前来源中单独搜索。
- JSON GET/POST 和苹果CMS 的 `page` / `pg` 不再硬编码为 1；结果底部可加载下一页。
- 聚合请求会跳过冷却中的接口，并在状态栏提示跳过数量。

### 2.4 源健康

- `SourceStatus` 新增 `latencyMs`、`failureStreak`、`cooldownUntil`，旧数据默认 0，保持 `qf_video_center_v1` 兼容。
- 手动测试与聚合搜索都会记录耗时；失败按连续次数进入 30 秒至 5 分钟冷却，成功清零。
- 首页接口卡与接口详情显示延迟、连续失败次数。

## 3. 源码变更

- 新增 `app/src/main/java/com/toolbox/allinone/media/VideoCmsDetail.kt`
- 新增 `app/src/main/java/com/toolbox/allinone/media/VideoSearchAggregator.kt`
- 修改 `app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt`
- 修改 `app/src/main/java/com/toolbox/allinone/media/VideoCenterStore.kt`
- 修改 `app/src/main/java/com/toolbox/allinone/media/VideoApiHome.kt`
- 修改 `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt`
- 修改 `app/build.gradle.kts`

## 4. 验证

- `:app:compileDebugKotlin`：通过。
- `:app:assembleDebug`：通过（BUILD SUCCESSFUL，9m 07s）。
- 产物：`app/build/outputs/apk/debug/app-arm64-v8a-debug.apk`，172 MB。
- `aapt2 dump badging`：`com.toolbox.allinone`，versionCode 56，versionName 2.9.3，minSdk 29，targetSdk 35。
- 离线质量门禁：XML 解析、Kotlin 文件扫描、路由重复、资源引用检查见构建日志。
- 未做真机逐集播放、真实第三方 CMS 多线路、聚合搜索 30 源压力测试；这些需要用户提供可访问接口后验收。
- 打包过程中曾因 `AppVersion.kt` 公告正文里的 `$地址` 被 Kotlin 当作字符串模板而失败；已改为 `${'$'}地址` 后重新打包通过。

## 5. 边界

- 未内置 Voyage APK 的第三方片源域名；没有复制其 WebView 嗅探、自动解析、HlsAdStripper、DRM/付费/登录绕过逻辑。
- 剧集仅解析接口返回的播放直链；不执行响应脚本，不绕过登录、付费或 DRM。
- 聚合搜索只覆盖视频接口，不包含自托管媒体服务器；同名合并以标题 + 年份为依据，可能把不同剪辑版合并，详情仍保留最全来源。
- 源健康状态只保存在本机，不是服务端监控；冷却只影响聚合搜索，手动单源测试仍可立即执行。

## 6. 下一步建议（按 opencode 路线）

1. HTML/CSS 规则源 v2 + 规则测试器（P0-2）。
2. 离线下载队列 + 离线片库（P1-3）。
3. IPTV EPG + 健康巡检 + 多线路 + DLNA 投屏（P1-4）。
4. 发现/榜单/想看（P1-5）。
5. 短剧竖屏连续播放（P2-6）。
