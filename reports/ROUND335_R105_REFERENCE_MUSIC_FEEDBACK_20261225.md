# ROUND335 · R105 参考 Voyage 1.1.5 music_dislike_*（9 条）+ music_feedback_*（9 条）不感兴趣原因与反馈管理

## 目标
- 对齐 1.1.5 `music_dislike_*` 9 条与 `music_feedback_*` 9 条中文文案，把「不感兴趣」升级为选原因、带有效期、可撤销、可自动到期恢复的反馈管理。

## 落地
- 新增 `MusicDislikeText.kt`（9 条）、`MusicFeedbackText.kt`（9 条）、`MusicFeedback.kt`（`MusicDislikeRules` 原因/有效期/到期清理、`MusicFeedbackStore` `qf_music_feedback` 持久化、`MusicFeedbackController` 与每日推荐/喜欢歌手同步）、`MusicFeedbackSheet.kt`（原因确认对话框 + 反馈列表/撤销面板）。
- `MusicDailyScreen.kt` 歌曲/歌手不感兴趣改为弹出原因对话框；新增暂不推荐计数与反馈入口；清除学习时清空反馈。`MusicMineScreen.kt` 新增「不感兴趣的内容」入口。
- 公告 `v2_6_music_dislike_r105_2026_12_25`、OpenSource R105 分组、README、CHANGELOG `CHANGELOG_v2.6_R105.md`。

## 边界 / 未做
- 风格「不推荐」沿用既有即时切换，不进入反馈列表；存量无反馈记录的屏蔽项不自动到期。
- 有效期：歌曲 7 天、音质差/听腻了 30 天、歌手 90 天；到期从屏蔽集合移除并丢弃记录；仅本机存储、不联网上报。
- 不新增工具（仍 125 项）、依赖、权限、Service、资产；未复制 APK 代码/资源；未接参考在线接口；版本 2.6 / 26。
- **未运行 Gradle 编译/测试/打包**，静态测试 `tools/test_round335_music_dislike.py` 通过，不能替代编译与真机验收。

## 静态验证
`python3 tools/test_round335_music_dislike.py`：文案 18 条全覆盖、原因选项/有效期/到期清理、反馈编解码、控制器同步、面板与入口接线、公告/文档、括号配平通过。