# 清风工具箱 v2.6 · R106 变更记录（2026-12-25）

## 主题：参考 Voyage 1.1.5 `music_profile_*`（25 条）落地「听歌画像」

### 新增
- `media/MusicProfileText.kt`：25 条 `music_profile_*` 中文文案常量。
- `media/MusicProfile.kt`
  - `MusicProfileRank`、`MusicProfileBucket`、`MusicPortrait` 模型。
  - `MusicProfileRules`：`formatDays`（365 天以上显示「一年」）、`formatMinutes`、`formatPlays`、`formatPeak`、`sourceLabel`（本机 / 在线域名 / 其他）、`build` 聚合活跃天数、最长连续天数、播放次数、听歌分钟、完播率、跳过率、收听最多时段、星期分布、音源分布与 Top 5 歌手/歌曲；无会话返回空画像。
- `media/MusicProfileScreen.kt`：`QfTopAppBarBack` + 画像页；加载本机 `previewUsage.mediaSessions` 并用 `PlayHistory` 补标题/歌手；指标网格、最多时段卡片、最常听歌手/歌曲榜单、音源与星期分布条形图；「清除听歌数据」二次确认，说明本机模式无服务器请求，清除本机会话、最近播放、不感兴趣记录并重置每日推荐与喜欢的歌手/语种。
- 数据层扩展：`PreviewUsageDao.deleteMediaSessions()`（仅删除 `usageType = 'media'`）、`PreviewUsageRepository.clearMediaSessions()`、`PreviewUsageGateway.clearMediaSessions()` 默认返回 `false`。

### 接线
- `ui/QfRoutes.kt`：新增 `QfRoutes.MUSIC_PROFILE = "music_profile"`。
- `ui/MainScreen.kt`：新增 `QfRoutes.MUSIC_PROFILE` 路由渲染 `MusicProfileScreen`。
- `media/MusicMineScreen.kt`：新增「听歌画像」入口。

### 边界与未做
- 当前为无登录本机模式：`SIGNED_OUT` / `SIGN_IN` 文案仅保留在常量中，登录与云同步未接入；不伪造在线画像或服务器清除结果。清除确认文案在本机模式页面额外说明「不会请求服务器」。
- 画像只统计本机 Room `preview_usage` 的 media 会话；未上报数据；清除操作未删除 `preview_usage` 中 reader 类型记录。
- 清除失败（Room 删除异常）时保留本机记录、提示「清除失败，请稍后重试」；成功才重置推荐偏好并刷新页面。
- 不新增工具（工具中心仍 125 项）、依赖、权限、Service、资产；未复制 APK 代码或资源，未接入参考在线接口；版本仍为 2.6 / versionCode 26。
- 本轮**未运行 Gradle 编译 / 测试 / 打包**，静态核对（`tools/test_round336_music_profile.py`）不能替代编译与真机验收。