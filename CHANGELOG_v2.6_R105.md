# 清风工具箱 v2.6 · R105 变更记录（2026-12-25）

## 主题：参考 Voyage 1.1.5 `music_dislike_*`（9 条）+ `music_feedback_*`（9 条）落地「不感兴趣原因与反馈管理」

### 新增
- `media/MusicDislikeText.kt`：9 条 `music_dislike_*` 文案常量。
- `media/MusicFeedbackText.kt`：9 条 `music_feedback_*` 文案常量。
- `media/MusicFeedback.kt`
  - `MusicDislikeReason`（不喜欢这首/不喜欢这位歌手/歌曲不对/音质差/听腻了）、`MusicFeedbackType`（歌曲/歌手）、`MusicFeedbackRecord`、`DislikeTarget`、`DislikeOption`。
  - `MusicDislikeRules`：歌曲 5 个原因选项与歌手专属原因；有效期（歌曲 7 天、音质差/听腻了 30 天、歌手 90 天）；到期时间文案；`reconcile` 到期后从每日推荐屏蔽集合中移除并丢弃记录。
  - `MusicFeedbackStore`：`qf_music_feedback` 本机 JSON 持久化（最多 300 条，损坏回退空列表）。
  - `MusicFeedbackController`：`add` 写入记录并同步每日推荐 `blockedTracks/blockedArtists`、把被屏蔽歌手从喜欢列表移除；`undo` 撤销记录并解除屏蔽；`reconcile` 清理过期记录与屏蔽项。
- `media/MusicFeedbackSheet.kt`
  - `MusicDislikeDialog`：歌曲可选 5 个原因，歌手仅确认对应原因；确认后关闭。
  - `MusicFeedbackSheet`：按歌曲/歌手分区展示暂不推荐记录、原因与「%s 前不推荐」到期时间，支持撤销并提示「已撤销 / 撤销失败，请稍后重试」。

### 接线
- `media/MusicDailyScreen.kt`：歌曲/歌手「不感兴趣」不再立即写入，改为打开原因确认对话框；确认后应用并提示「将减少此类推荐」；新增「暂不推荐」计数与「不感兴趣的内容」入口；清除学习记录时同步清空反馈记录。
- `media/MusicMineScreen.kt`：新增「不感兴趣的内容」入口与反馈面板挂载。

### 边界与未做
- 风格「不推荐」沿用既有即时切换，不进入反馈列表；仅歌曲与歌手反馈带原因、有效期与撤销。
- 存量无反馈记录的屏蔽项（如历史数据）不会自动到期，仍可在原入口移除；只有带反馈记录的屏蔽项按到期时间恢复。
- 反馈仅保存在本机 SharedPreferences，不联网、不上报。
- 不新增工具（工具中心仍 125 项）、依赖、权限、Service、资产；未复制 APK 代码或资源，未接入参考在线接口；版本仍为 2.6 / versionCode 26。
- 本轮**未运行 Gradle 编译 / 测试 / 打包**，静态核对（`tools/test_round335_music_dislike.py`）不能替代编译与真机验收。