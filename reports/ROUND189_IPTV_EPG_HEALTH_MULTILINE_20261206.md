# Round189：IPTV EPG 节目单、健康巡检与多线路回退

- 版本：2.9.7 / versionCode 60
- 日期：2026-12-06
- 范围：现有 `OnlineCinema` IPTV 模块，不改公版片库和影片许可校验
- 审查：opencode 1.19.6，`opencode/big-pickle`，只读审计日志 `round189_opencode_audit.log`

## 1. 审查结论

opencode 只读审计确认现有模块已有 M3U/M3U8 导入、`probeChannel()` 单频道探测、片单/收藏和 ExoPlayer 播放，缺口是：

- EPG：`IptvChannel.tvgId` 未消费，没有 XMLTV 抓取、now/next 或界面。
- 健康巡检：只有手动单频道探测，没有批量、持久化或筛选。
- 多线路：`parseM3u()` 按 URL 去重，同一频道多条线路会变成多条重复频道，播放器也不会回退。

建议的最小方案是：新增 EPG/健康数据类；`parseM3u()` 按 `tvg-id`（缺失时名称+分组）合并主备链；播放器接收直链列表并在失败时切换；巡检结果按 URL 持久化。

## 2. 实现

### EPG 节目单

- 新增 `IptvEpg.kt`：`EpgProgram`、`EpgChannel`、`IptvEpg.parse()`、`parseXmltvTime()`。
- 使用 Jsoup XML 解析器读取 XMLTV `channel` / `display-name` / `programme` / `title` / `desc`。
- 时间支持 `yyyyMMddHHmmss +0800`、`XX`、`XXX` 和无时区格式；无 `stop` 时按 30 分钟。
- 最多 1000 个频道、30000 档节目、每频道 1000 档；空标题、坏时间、`stop <= start` 的节目跳过。
- `OnlineCinemaRepository.fetchEpg()` 复用 8 MB 上限、8 秒连接 / 15 秒读取超时和 HTTP(S) 校验。
- `IptvStore` 新增 `epgUrl()` / `saveEpgUrl()`，只保存地址，不持久化整份 EPG。
- 直播页新增“EPG 节目单”卡：输入 XMLTV 地址、加载、清除；频道行优先按 `tvgid`、缺失时按名称匹配，显示当前节目、结束时间和下一档。
- 页面每 30 秒刷新当前时间，节目单跨过整点后自动切换。

### 健康巡检

- 新增 `IptvHealth` 和 `IptvHealthStore`，结果按直链保存在 `qf_online_cinema_v1` 的 `iptv_health`，最多 3000 条。
- 直播页新增“频道巡检”卡：对当前筛选结果最多 60 个频道，4 路并发，只调用现有 `probeChannel()` 的 GET + Range 探测。
- 每批完成即写回本机并刷新界面；频道行显示“巡检可用/不可用 + 延迟”；支持“只看巡检可用”。
- 手动单频道“检测线路”也会写入同一份健康记录。

### 多线路回退

- `IptvChannel` 新增 `backupUrls: List<String> = emptyList()`，默认值保证旧数据兼容。
- `parseM3u()` 按 `channelKey()` 合并：优先 `tvg-id`，缺失时使用“名称 + 分组”；主链保留第一条，其余进入 `backupUrls`，最多 5 条。
- `IptvStore` 读写 `backupUrls`；`allChannels()` 跨片单再次合并同一频道，避免同一频道出现多张卡。
- 播放器 `token` 继续兼容单 URL；多线路时把 JSON 数组 Base64 后传入。播放失败自动切下一条，标题区显示 `1/3 线路`；全部失败才显示错误，手动“重试”从第一条重新开始。
- 只处理 http/https 直链，不保存请求头、Cookie 或登录信息。

## 3. 验证

- `:app:compileDebugKotlin`：通过。
- `:app:assembleDebug`：通过（BUILD SUCCESSFUL，5m 47s）。
- 产物：`app/build/outputs/apk/debug/app-arm64-v8a-debug.apk`，173 MB。
- `aapt2 dump badging`：`com.toolbox.allinone`，versionCode 60，versionName 2.9.7。
- `:app:testDebugUnitTest --tests com.toolbox.allinone.media.onlinecinema.IptvEpgTest`：3/3 通过。
  - XMLTV 频道/节目/时间解析；
  - 坏时间、空标题节目过滤；
  - 同 `tvg-id` 两条 M3U 直链合并为主链 + 1 条备用链。
- 离线质量门禁：XML 157/157 解析通过，Kotlin 526 个文件扫描，101 个 Composable 目的地无重复路由，146 个资源引用无未解析项；`style/Theme.ToolboxApp` 多限定符重复为项目既有告警。
- 待真机：真实 XMLTV 覆盖率、频道 `tvg-id` 不一致时的名称匹配、不同设备 ExoPlayer 的错误类型与自动回退、批量巡检被源端限流。

## 4. 边界

- 未内置任何第三方直播源、EPG 地址或片源域名；地址由用户自行提供并确认授权。
- 不执行 EPG/播放列表中的脚本，不打开 WebView，不绕过 DRM、登录、付费墙或广告。
- EPG 只在内存中保存本次解析结果；退出页面后需重新加载，避免把大体积节目单写入 SharedPreferences。
- 巡检只代表当前网络下的一次 HTTP 探测，不等于频道全程可播放。
