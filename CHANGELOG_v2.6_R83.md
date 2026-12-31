# 清风工具箱 v2.6 · R83 变更记录（Voyage 1.1.5 短剧预约 / 上线提醒）

日期：2026-12-24
版本：`versionName = "2.6"`、`versionCode = 26`（保持不变）
范围：接着 R82，按官方最新 **Voyage 1.1.5** 新增的短剧预约 / 上线字符串（`short_drama_release_text`、`short_drama_release_text_count`、`short_drama_releases_summary`）与既有短剧更新提醒文案，为清风影厅的短剧详情弹窗与竖屏播放页补齐「预约更新 → 本地集数增长判定上线 → 应用内提醒 / 本地通知」流程。

> 重要：按用户长期约束，**本轮未运行 Gradle / compile / test / assemble / 打包 / 构建**，未进行真机安装，也未使用平台浏览器。以下为源码、交互接线与文档交付；静态核对与逻辑镜像不能替代编译和真机验收。
>
> 口径说明：清风没有 Voyage 的短剧上映日程后端，本轮的「已上线」是**本地集数基线增长触发**：预约时记录当前单线路最大集数，后续再次打开详情 / 竖屏页看到更大集数时标记为已上线。它**不是**真实上映日期或在线接口查询结果，不能保证在用户未打开页面的情况下自动发现新剧。

## 一、背景与依据

- 事实：`/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml` 中新增三条中文串：
  - 行 10947：`short_drama_release_text` = 「已上线，去看看」
  - 行 10948：`short_drama_release_text_count` = 「已上线，共 %1$d 集」
  - 行 10949：`short_drama_releases_summary` = 「%1$d 部预约的短剧已上线」
- 事实：1.1.5 同表保留了短剧更新提醒文案（行 10950–10953）：
  - `short_drama_update_text` = 「已更新至第 %1$d 集」
  - `short_drama_updates_channel` = 「短剧更新」
  - `short_drama_updates_channel_desc` = 「追剧有新集、预约的短剧上线时提醒」（1.1.4 同键为「追剧的短剧有新集时提醒」，R83 按 1.1.5 原文）
  - `short_drama_updates_summary` = 「%1$d 部追剧已更新」
- 事实：清风现有短剧能力位于 `media/VideoCmsDetail.kt`（剧集详情弹窗）与 `media/VideoShortDramaScreen.kt`（9:16 竖屏连播页）；`VideoCenterScreen.kt` 的 `onVerticalPlay` 会把同一 `cmsSeriesTitle.ifBlank { entry.title }` 编码为 `encodedTitle`，因此两处可用同一剧名作为预约 key。
- 本轮未处理：1.1.5 的 `floating_window_*`（视频小窗，现有画中画另有体系）、`radio_floating_ball_*`（项目无电台模块）、`music_daily_plugin_off`（项目无插件管理 UI）。本轮也不新增短剧上映日期字段或在线接口。

## 二、实现内容

### 1. 新增 `media/ShortDramaReservations.kt`（281 行）

| 能力 | 实现 |
|---|---|
| 本地存储 | `SharedPreferences`（`qf_short_drama_reservations_v1`）+ JSON 数组（key `items`），最多保存 60 条，损毁 JSON 静默降级为空列表；仅存本机，不上传 |
| 预约 key | `normalizeShortDramaTitle(title)`：`trim + lowercase(Locale.ROOT) + 折叠空白`；片名做 key，同名 / 仅大小写或空白差异的剧视为同一条预约 |
| 集数基线 | `shortDramaEpisodeCount(lines)` 取所有线路中最大 `episodes.size`（不把多线路重复集数相加）；预约时存入 `episodeCount`，`latestEpisodeCount` 同步初始化 |
| 预约 / 取消 | `toggle(context, title, cover, sourceLabel, episodeCount)` 返回 `ShortDramaReservationToggle(reserved)`；取消预约时同时撤回该剧的通知 |
| 上线判定 | `checkAndMarkReleased(context, title, episodeCount)`：当前集数 ≤ 基线不动作；大于基线则更新 `episodeCount / latestEpisodeCount`，置 `released = true`、`releasedAt`，尝试发通知，返回 `ShortDramaReleaseCheck(reservation, newlyReleased)` |
| 确认提醒 | `markSeen(context, title)` 只清 `released` 并置 `notified = true`，**保留当前集数基线**，下次集数继续增长会重新触发；同时撤回该剧通知 |
| 批量确认 | `markAllSeen(context)` 一次性确认所有已上线提醒并撤回对应通知，仍保留预约与基线 |
| 查询 | `list`、`find`、`isReserved`、`released`（按 `releasedAt` 倒序）、`releasedCount` |
| 文案 | `shortDramaReleaseCountText(count)` → 「已上线，共 N 集」；`shortDramaReleasesSummaryText(count)` → 「N 部预约的短剧已上线」；`SHORT_DRAMA_RELEASE_ACTION` = 「已上线，去看看」 |
| 本地通知 | 仅 API 33+ 检查 `POST_NOTIFICATIONS` 权限；已有权限才发通知，无权限返回 false 且静默保留应用内提醒。渠道 `short_drama_updates`，名称 / 描述使用 1.1.5 原文；`NotificationCompat.Builder` 使用 `R.drawable.ic_notification`、标题「短剧更新」、正文「《标题》已上线，共 N 集」；`PendingIntent` 指向 `MainActivity`；`shortDramaNotificationId(title)` 按剧名散列到 4320–5343，避免多部剧互相覆盖；整个通知过程 `runCatching` 包裹，不因通知失败影响预约状态 |

### 2. 详情弹窗 `media/VideoCmsDetail.kt`（496 行）

- 引入 `LocalContext`、`LaunchedEffect`；`seriesEpisodeCount = remember(lines) { shortDramaEpisodeCount(lines) }`，预约基线用单线路最大集数，避免旧展示 `episodeCount = lines.sumOf { ... }` 跨线路重复计数。
- 标题 / 简介下方新增操作行：
  - 未预约：`Surface` 按钮「预约更新」+ 说明「预约后集数更新时提醒」；
  - 已预约：按钮变主题色「已预约」+ 说明「当前共 N 集，有新集时提醒」；再次点击取消预约。
- 打开弹窗时 `LaunchedEffect(entry.id, entry.url, seriesTitle, seriesEpisodeCount)` 调用 `checkAndMarkReleased`，并刷新预约状态；若当前预约 `released = true`，显示主题色横幅：
  - 左侧文案 `shortDramaReleaseCountText(latestEpisodeCount)`（「已上线，共 N 集」）；
  - 右侧 `QfTextButton`「已上线，去看看」：`markSeen` 后调用 `onPlay(selectedLine, 第一集)`；`VideoCenterScreen` 的 `onPlay` 内部会先关闭详情弹窗再播放首集。
- 预约 / 取消不改变现有线路选择、选集列表与竖屏入口。

### 3. 竖屏短剧页 `media/VideoShortDramaScreen.kt`（919 行）

- 状态：`seriesEpisodeCount`、`reservation`、`releasedReservations`、`showReleasedDialog`；进入页面 `LaunchedEffect(seriesTitle, seriesEpisodeCount)` 调用 `checkAndMarkReleased` 并刷新列表。
- 顶部操作行（关闭按钮右侧）新增胶囊按钮：「预约」/「已预约」（已预约时文字为暖橙色）；点击 `toggle` 并刷新状态。
- 顶部横幅区域（状态栏下方、关闭行下方）：
  - 当本机存在任意已上线预约时显示摘要胶囊 `N 部预约的短剧已上线`，点击打开 `AlertDialog` 列出每部已上线剧名与「已上线，共 N 集」；
  - 当前播放剧已上线时，在其下再显示「已上线，共 N 集」+ 胶囊按钮「已上线，去看看」，点击 `markSeen` 清除当前提醒（保留在竖屏页继续观看）。
- `AlertDialog` 的确认按钮「已上线，去看看」调用 `markAllSeen` 一次性确认所有已上线提醒并关闭弹窗；「关闭」只收起弹窗。
- 快进 / 快退提示条在有上线横幅时下移到 `142.dp`（无横幅仍 `64.dp`），避免与摘要胶囊重叠。

### 4. 通知行为与文案

- 通知渠道只在首次实际发通知时创建（API 26+）：`NotificationChannel(CHANNEL_ID, "短剧更新", IMPORTANCE_DEFAULT)`，description 为「追剧有新集、预约的短剧上线时提醒」。
- 预约 / 取消、确认提醒、批量确认都会调用 `NotificationManagerCompat.cancel` 撤回对应通知；通知被点击后 `autoCancel` 移除。
- 本轮**没有新增权限请求流程**：`AndroidManifest.xml` 已声明 `POST_NOTIFICATIONS`（行 33），若用户此前未授予或在系统设置中关闭，应用内横幅仍正常显示，只是不发系统通知。

## 三、修改与新增文件

| 文件 | 变更 |
|---|---|
| `app/src/main/java/com/toolbox/allinone/media/ShortDramaReservations.kt` | 新增（281 行）：本地预约、集数基线、上线判定、通知与撤回 |
| `app/src/main/java/com/toolbox/allinone/media/VideoCmsDetail.kt` | 修改（496 行）：预约按钮、说明、上线横幅与首集播放 |
| `app/src/main/java/com/toolbox/allinone/media/VideoShortDramaScreen.kt` | 修改（919 行）：顶部预约胶囊、摘要胶囊、已上线列表弹窗、当前剧横幅与提示条避让 |
| `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt` | 新增 R83 公告并置顶（版本仍 2.6 / 26） |
| `app/src/main/java/com/toolbox/allinone/ui/screens/OpenSourceScreen.kt` | 置顶 R83 Voyage 1.1.5 短剧预约 / 更新字符串参考分组 |
| `README.md` | 当前版本标题改 R83，新增 R83 增强说明与变更索引 |
| `CHANGELOG_v2.6_R83.md`、`reports/ROUND313_R83_VOYAGE_SHORT_DRAMA_RESERVATIONS_20261224.md` | 本轮变更记录与报告 |

未新增 Gradle 依赖、资产、权限或工具（工具中心仍 124 项）；未打包 Voyage 代码 / 资源，`THIRD_PARTY_NOTICES.md` 无需变更。

## 四、验证结果（静态 / 逻辑镜像，未编译）

- 括号 / 词法配平：对 `ShortDramaReservations.kt`、`VideoCmsDetail.kt`、`VideoShortDramaScreen.kt`、`AppVersion.kt`、`OpenSourceScreen.kt` 去除字符串 / 字符 / 注释（支持 `"""`、`//`、`/* */`）后检查 `()[]{}`，全部 OK。
- 接线与文案核对：`grep` 确认 `ShortDramaReservations` 在详情弹窗与竖屏页均有预约、判定、确认与列表接线；「已上线，去看看」「已上线，共 N 集」「N 部预约的短剧已上线」「短剧更新」「追剧有新集、预约的短剧上线时提醒」与 1.1.5 `strings.xml` 对应行逐字一致。
- Python 镜像核对（按源码同规则重写）：
  - `normalizeShortDramaTitle`：`trim + lowercase + 折叠空白` 2 组断言通过；
  - `shortDramaEpisodeCount`：空列表 0、多线路取最大 3 通过；
  - `shortDramaReleaseCountText / shortDramaReleasesSummaryText`：24 集 / 负数夹 0 / 2 部摘要通过；
  - 预约状态机：基线 10 时检查 10 不触发 → 检查 12 触发且基线更新 12 → 重复检查 12 不重复触发 → `markSeen` 后 `released=false` / `notified=true` → 检查 15 再次触发 → 检查 14 不回退基线，全部通过；
  - `shortDramaNotificationId`：3 个剧名均落在 4320–5343 区间。
- 未运行 Gradle 编译 / 打包，未新增依赖、未新增工具（工具中心仍 124 项）；未使用平台浏览器。

## 五、已知限制与风险

- **不是上映日程**：仅当用户在预约后再次打开该剧详情弹窗或竖屏页、且看到更大集数时才会触发「已上线」；没有后台轮询 / 推送，也没有在线接口，无法在未打开应用时发现新剧；若剧集一次更新多集只显示最新总数，不显示「已更新至第 N 集」的逐次变化。
- **基线语义**：已完结的老剧预约后不会自动变成已上线；取消再预约会把基线重置为当前集数。同名但不同年份 / 版本的短剧会命中同一条预约（仅按标准化片名字符串，不含年份 / 来源 ID）。
- **通知权限与 ID**：本轮未新增运行时权限申请，用户未授予 `POST_NOTIFICATIONS` 时只有应用内提醒；通知 ID 由剧名散列到 1024 个槽位，极端情况下不同剧可能碰撞并互相覆盖；点击通知只打开 `MainActivity`，没有深链直接跳到对应短剧。
- **无系统弹窗/后台服务**：预约记录随应用私有存储，清除应用数据会丢失；未做备份 / 云同步。
- **未编译 / 未真机**：新增 Compose 接线（`Surface(onClick = ..., border = ...)`、`AlertDialog`、`remember(playlist)`、`LaunchedEffect`、通知渠道与 `NotificationManagerCompat`）仅做静态核对；静态检查不能替代编译与真机验收，可能存在导入、主题配色、状态栏避让或通知权限等运行期问题。