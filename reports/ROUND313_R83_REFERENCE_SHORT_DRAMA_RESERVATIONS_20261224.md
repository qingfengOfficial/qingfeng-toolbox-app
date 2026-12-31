# ROUND313 · R83 Voyage 1.1.5 短剧预约 / 上线提醒移植报告

日期：2026-12-24
工程：`/home/user/Doubao/chats/38458298403296514/src`
版本：清风工具箱 v2.6（`versionCode 26`，未变更）
参考：官方最新 `voyage-release-1.1.5-arm64-v8a.apk` 解包资源 `res/values-b+zh+Hans/strings.xml`

> 合规声明：按用户长期约束，**本轮未运行任何 Gradle 任务（sync / compile / test / assemble / package / build）**，未安装真机，**未使用平台浏览器**，未复制 Voyage APK 内代码或资源。

## 一、目标与依据

R82 已交付 1.1.5 新增的音乐悬浮球；用户要求继续开发。R83 从 1.1.5 剩余新增串中选取与清风影厅短剧模块直接对应、无需新增依赖 / 权限申请 / 在线接口的一组：

| 1.1.5 字符串 key | 中文字符串（实读） | 行号 | 清风现状 | R83 处理 |
|---|---|---|---|---|
| `short_drama_release_text` | 已上线，去看看 | 10947 | 短剧只有播放与追剧进度，没有预约与上线提醒 | 详情弹窗 / 竖屏页已上线横幅按钮 |
| `short_drama_release_text_count` | 已上线，共 %1$d 集 | 10948 | 无 | `shortDramaReleaseCountText(count)` 用于横幅与弹窗列表 |
| `short_drama_releases_summary` | %1$d 部预约的短剧已上线 | 10949 | 无 | 竖屏页顶部摘要胶囊与列表弹窗标题 |
| `short_drama_update_text` | 已更新至第 %1$d 集 | 10950 | 1.1.4 已存在，但无短剧更新通知 | 本轮作为既有上下文参考，未单独做「第 N 集」更新横幅 |
| `short_drama_updates_channel` | 短剧更新 | 10951 | 无对应通知渠道 | 通知渠道名称与通知标题 |
| `short_drama_updates_channel_desc` | 追剧有新集、预约的短剧上线时提醒 | 10952 | 1.1.4 为「追剧的短剧有新集时提醒」 | 渠道描述按 1.1.5 原文 |
| `short_drama_updates_summary` | %1$d 部追剧已更新 | 10953 | 无 | 未使用；本轮只做预约 / 上线，不假装有真实追剧更新日程 |

- 事实：清风没有 Voyage 的短剧上映日程/后端接口，无法得知真实上线日期或在线集数。
- 【决策】采用**本地集数基线**语义：预约时记录「当前所有线路中最大单线路集数」为基线；之后在详情弹窗或竖屏页再次看到更大集数时，标记该预约 `released = true`，在应用内展示 1.1.5 三条新增文案，并在已有 `POST_NOTIFICATIONS` 权限时发送本地通知。
- 【明确非目标】不是真实上映日程、不做后台轮询 / 服务、不抓取第三方短剧接口、不复制 APK 代码 / 资源、不新增工具或依赖、不改版本号、不运行 Gradle。

## 二、实现的架构与交互

### 1. `media/ShortDramaReservations.kt`（新增，281 行）

- 常量：
  - `SHORT_DRAMA_RELEASE_ACTION = "已上线，去看看"`
  - `SHORT_DRAMA_UPDATE_CHANNEL_NAME = "短剧更新"`
  - `SHORT_DRAMA_UPDATE_CHANNEL_DESC = "追剧有新集、预约的短剧上线时提醒"`
  - `ShortDramaReservations.CHANNEL_ID = "short_drama_updates"`
- 格式化：
  - `shortDramaReleaseCountText(count)` → `已上线，共 ${count.coerceAtLeast(0)} 集`
  - `shortDramaReleasesSummaryText(count)` → `${count.coerceAtLeast(0)} 部预约的短剧已上线`
- 纯函数：
  - `normalizeShortDramaTitle(title)` = `trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")`
  - `shortDramaEpisodeCount(lines)` = `lines.maxOfOrNull { it.episodes.size } ?: 0`（不把多线路集数相加）
  - `shortDramaNotificationId(title)` = `4320 + (normalized.hashCode() and 0x3FF)`，范围 4320–5343
- 数据模型：
  - `ShortDramaReservation(key, title, cover, sourceLabel, episodeCount, reservedAt, latestEpisodeCount, released, releasedAt, notified)`
  - `ShortDramaReservationToggle(reserved)`
  - `ShortDramaReleaseCheck(reservation, newlyReleased)`
- 存储（`object ShortDramaReservations`）：
  - `SharedPreferences("qf_short_drama_reservations_v1")` 的 `items` 键保存 JSON 数组，最多 60 条；损坏 JSON 静默降级为空；`list()` 按 `reservedAt` 倒序。
  - `find / isReserved` 按标准化片名查找。
  - `toggle(...)`：已存在则删除并撤回对应通知；不存在则以当前单线路最大集数为基线新建 `released = false` 记录，插到列表头部并截断 60 条。
  - `checkAndMarkReleased(...)`：仅在 `current > episodeCount` 时更新 `episodeCount / latestEpisodeCount`、置 `released = true`、`releasedAt`，保存后调用 `notifyReleased`；发送成功再写入 `notified = true`；返回最新记录与是否本次新触发。
  - `markSeen(context, title)`：仅清 `released = false`、`notified = true`，保留当前基线并撤回通知；下次集数再增长会重新触发。
  - `markAllSeen(context)`：一次性确认列表里全部已上线项并撤回各自通知，保留预约与基线。
  - `released(context)` 返回按 `releasedAt` 倒序的已上线列表；`releasedCount(context)` 返回数量。
- 通知：
  - `notifyReleased`：API 33+ 先检查 `Manifest.permission.POST_NOTIFICATIONS`，非 granted 直接返回 false（不抛异常）；`ensureChannel` 在 API 26+ 创建 `"短剧更新"` 渠道并写 1.1.5 描述；通知正文 `"《${title}》" + shortDramaReleaseCountText(latestEpisodeCount)`；`PendingIntent.getActivity` 指向 `MainActivity`，requestCode / notify id 使用 `shortDramaNotificationId(title)`；`autoCancel(true)`、`PRIORITY_DEFAULT`；整个流程 `runCatching` 包裹。
  - `cancelNotification` 在取消预约、`markSeen`、`markAllSeen` 时撤回对应通知。

### 2. `media/VideoCmsDetail.kt`（496 行）

- 新增 `LocalContext`、`LaunchedEffect` 导入；在 `seriesTitle` / `selectedLine` 之后建立：
  - `seriesEpisodeCount = remember(lines) { shortDramaEpisodeCount(lines) }`
  - `reservation` 状态（key 为 `entry.id, entry.url, seriesTitle`）
  - `LaunchedEffect(entry.id, entry.url, seriesTitle, seriesEpisodeCount)` 调用 `checkAndMarkReleased` 并写回 `reservation`。
- 弹窗内容中，原 `Spacer(12.dp) + LazyColumn` 之前插入：
  - 预约操作行：`Surface(onClick = toggle(...))` 胶囊「预约更新」/「已预约」+ 说明文字「预约后集数更新时提醒」/「当前共 N 集，有新集时提醒」；已预约时用主题色浅底 + 主题色描边。
  - 若 `reservation?.released == true`，显示上线横幅：左侧 `shortDramaReleaseCountText(latestEpisodeCount)`，右侧 `QfTextButton`「已上线，去看看」；点击先 `markSeen`、刷新状态，再取 `selectedLine.episodes.firstOrNull()` 调 `onPlay(selectedLine, it)`。`VideoCenterScreen.kt` 的 `onPlay` 回调（约 1302 行）会先 `cmsDetailEntry = null` 关闭弹窗再 `playCmsEpisode`，因此能直接开播第一集。
- 原 `episodeCount = lines.sumOf { it.episodes.size }` 保留给既有 UI 展示；预约 / 上线统一用单线路最大集数 `seriesEpisodeCount`，避免多线路重复计数虚高。

### 3. `media/VideoShortDramaScreen.kt`（919 行）

- 新增 `BorderStroke`、`AlertDialog`、`TextButton` 导入；在 `if (episodes.isEmpty()) return` 后、`pagerState` 前建立：
  - `seriesEpisodeCount = remember(playlist) { shortDramaEpisodeCount(playlist.lines) }`
  - `reservation`、`releasedReservations`、`showReleasedDialog` 状态
  - `LaunchedEffect(seriesTitle, seriesEpisodeCount)` 调用 `checkAndMarkReleased` 并刷新预约 / 已上线列表。
- 顶部 `Row`：关闭按钮后新增胶囊「预约」/「已预约」（已预约用暖橙色 `0xFFFFB74D`），点击 `toggle(context, seriesTitle, sourceLabel = "竖屏短剧", episodeCount = seriesEpisodeCount)` 并刷新。
- 顶部 Row 下、播放按钮前新增提醒层（`Alignment.TopCenter` + `statusBarsPadding()` + `top = 58.dp`）：
  - `releasedReservations.isNotEmpty()` 时显示摘要胶囊 `shortDramaReleasesSummaryText(size)`，点击 `showReleasedDialog = true`；
  - 当前剧预约 `released == true` 时，在摘要下显示「已上线，共 N 集」+ 胶囊「已上线，去看看」；点击 `markSeen` 并刷新（留在竖屏页继续看）。
- `AlertDialog`（`showReleasedDialog`）：
  - 标题「预约短剧已上线」；
  - 正文列出 `releasedReservations` 每项剧名 + `shortDramaReleaseCountText(latestEpisodeCount)`；
  - 确认按钮「已上线，去看看」调 `markAllSeen(context)` 并刷新 / 关闭；取消按钮「关闭」仅关闭弹窗。
- 快进 / 快退提示条 `padding(top = if (releasedReservations.isNotEmpty()) 142.dp else 64.dp)`，避免与上线摘要 / 当前剧横幅重叠。
- 剧名一致性核对：`VideoShortDramaScreen` 的 `seriesTitle` 解码自 `encodedTitle`；`VideoCenterScreen.kt` 约 1313 行编码的是 `series.cmsSeriesTitle.ifBlank { series.title }`，与 `VideoCmsDetailDialog` 的 `seriesTitle` 完全相同，因此两处预约 key 可命中同一条记录。

## 三、文件变更清单

| 文件 | 类型 | 内容 |
|---|---|---|
| `app/src/main/java/com/toolbox/allinone/media/ShortDramaReservations.kt` | 新增 281 行 | 本地预约存储、标准化片名、集数基线、上线判定、文案格式化、通知与撤回 |
| `app/src/main/java/com/toolbox/allinone/media/VideoCmsDetail.kt` | 修改（496 行） | 预约按钮 / 说明、打开时检查、已上线横幅与首集播放 |
| `app/src/main/java/com/toolbox/allinone/media/VideoShortDramaScreen.kt` | 修改（919 行） | 顶部预约胶囊、已上线摘要胶囊、当前剧横幅、已上线列表弹窗、seekHint 避让 |
| `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt` | 修改 | 新增 R83 公告并置顶（仍 2.6 / 26） |
| `app/src/main/java/com/toolbox/allinone/ui/screens/OpenSourceScreen.kt` | 修改 | R83 Voyage 1.1.5 短剧预约 / 更新字符串参考分组置顶 |
| `README.md` | 修改 | 标题改 R83、新增 R83 增强说明、变更索引加 `CHANGELOG_v2.6_R83.md` |
| `CHANGELOG_v2.6_R83.md` | 新增 | 变更记录 |
| `reports/ROUND313_R83_VOYAGE_SHORT_DRAMA_RESERVATIONS_20261224.md` | 新增 | 本报告 |

未新增 Gradle 依赖、资产、权限、工具或第三方许可；`AndroidManifest.xml` 无需修改（`POST_NOTIFICATIONS` 已在第 33 行声明）；`THIRD_PARTY_NOTICES.md` 无需变更（未打包 Voyage 代码 / 资源）。

## 四、验证记录（静态与镜像，未编译）

1. **括号 / 词法配平**：对 5 个改动 Kotlin 文件去除字符串 / 字符 / 注释（支持 `"""`、`//`、`/* */`）后检查 `()[]{}`，全部 OK：
   - `ShortDramaReservations.kt`（281 行）OK
   - `VideoCmsDetail.kt`（496 行）OK
   - `VideoShortDramaScreen.kt`（919 行）OK
   - `AppVersion.kt` OK
   - `OpenSourceScreen.kt` OK
2. **接线与文案核对**（`grep`）：
   - `ShortDramaReservations.toggle` 在 `VideoCmsDetail.kt`（238 行附近）与 `VideoShortDramaScreen.kt`（593 行附近）各有 1 处调用；
   - `checkAndMarkReleased` 在详情弹窗与竖屏页各 1 处（均在 `LaunchedEffect`）；
   - `markSeen` 在详情横幅按钮、竖屏当前剧横幅按钮各 1 处；`markAllSeen` 在竖屏 `AlertDialog` 确认按钮 1 处；
   - `shortDramaReleaseCountText` 用于详情横幅、竖屏当前剧横幅、竖屏弹窗列表与通知正文；`shortDramaReleasesSummaryText` 用于竖屏摘要胶囊；
   - 文案「已上线，去看看」「已上线，共 N 集」「N 部预约的短剧已上线」「短剧更新」「追剧有新集、预约的短剧上线时提醒」与 1.1.5 `strings.xml` 行 10947–10952 逐字对应；
   - `VideoCenterScreen.kt` 约 1313 行 `encodeShortDramaTitle(series.cmsSeriesTitle.ifBlank { series.title })` 与详情弹窗 `seriesTitle` 表达式一致。
3. **Python 镜像逻辑测试**：按源码同规则重写并通过：
   - `normalizeShortDramaTitle`：`「  《测试 短剧》\n第 2 季 」 → 「《测试 短剧》 第 2 季」`、`「A   B」 → 「a b」`；
   - `shortDramaEpisodeCount`：`[] → 0`、`[[1,2,3],[1,2]] → 3`；
   - `shortDramaReleaseCountText / SummaryText`：`24 → 已上线，共 24 集`、`-1 → 已上线，共 0 集`、`2 → 2 部预约的短剧已上线`；
   - 预约状态机：基线 10 检查 10 不触发；检查 12 触发且 `latestEpisodeCount = 12`；再次检查 12 不重复触发；`markSeen` 后 `released = false` / `notified = true`；检查 15 再次触发；检查 14 不回退基线（`episodeCount = 15`）；
   - `shortDramaNotificationId`：3 个测试剧名得到 5200 / 5080 / 4795，全部位于 4320–5343；源码用 `and 0x3FF` 掩码，范围对所有输入成立。
4. **未编译 / 未真机**：没有运行任何 Gradle 任务；未生成 APK 或源码包；未使用平台浏览器；未安装真机。

## 五、限制、风险与后续候选

- 本地集数增长触发而非真实上映日程：未打开应用 / 未进入详情或竖屏页不会发现新集；无后台 Worker、无推送、无短剧在线接口。
- 预约按标准化片名去重，同名不同年份 / 版本会合并；取消后重预约会把基线重置为当前集数；最多 60 条，超出后新预约保留、旧的被截断。
- 未新增 `POST_NOTIFICATIONS` 运行时申请：未授权时只有应用内提醒；通知 id 碰撞窗口 1024；点击通知仅打开主页，无短剧深链。
- 竖屏 `AlertDialog` 的「已上线，去看看」是批量确认提醒（`markAllSeen`），不逐部跳转；需要看某部时仍从列表 / 详情进入。
- 未编译 / 未真机：`Surface(onClick = ..., border = ...)`、`AlertDialog`、`TextButton`、`NotificationManagerCompat` 与 `remember(playlist)` 仅做静态核对，可能仍存在导入、Compose 签名、主题配色或状态栏避让等编译期/运行期问题，需获得授权后增量编译与真机点击验证。

后续候选（待用户拍板）：① 1.1.5 `floating_window_*` 五条（放大小窗 / 隐藏控制 / 恢复默认大小 / 显示控制 / 视频小窗）对应的在线影厅视频小窗增强；② 对 R80–R83 做授权增量编译验证；③ 如后续确有短剧上线日期数据源，再评估把本地基线升级为真实日程，不冒称现有实现是在线上映提醒。