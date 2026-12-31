# ROUND334 · R104 参考 Voyage 1.1.5 music_taste_*（9 条）+ music_onboarding_*（8 条）推荐偏好与首次引导

## 目标
- 对齐 1.1.5 `music_taste_*` 9 条与 `music_onboarding_*` 8 条中文文案，落地推荐偏好、首次引导与每日推荐评分加权。

## 落地
- 新增 `MusicTasteText.kt`（9 条）、`MusicOnboardingText.kt`（8 条）、`MusicTaste.kt`（偏好模型/候选歌手/合并每日偏好/`qf_music_taste` 持久化）、`MusicTasteSheet.kt`（首次引导与设置面板）。
- `MusicDailyPicks.kt` 增加 `DAILY_LANGUAGES`、`likedArtists`/`likedLanguages`、关键词语种估算与评分加权；`MusicDailyStore.save` 改为 `commit()` 并返回 `Boolean`。
- `MusicDailyScreen.kt` 首次进入自动弹出引导、新增偏好设置入口与画像卡片、清除学习时保留并合并推荐偏好；`MusicMineScreen.kt` 新增「推荐偏好」入口。
- 公告 `v2_6_music_taste_r104_2026_12_25`、OpenSource R104 分组、README、CHANGELOG `CHANGELOG_v2.6_R104.md`。

## 边界 / 未做
- 语种按标题/歌手/专辑关键词估算，不做音频声学识别；偏好仅存本机、不联网、不接入在线推荐。
- 首次引导跳过即标记完成但不清空已选偏好；`QfRoutes.MUSIC_PROFILE` 入口由 R106 路由承接。
- 不新增工具（仍 125 项）、依赖、权限、Service、资产；未复制 APK 代码/资源；未接参考在线接口；版本 2.6 / 26。
- **未运行 Gradle 编译/测试/打包**，静态测试 `tools/test_round334_music_taste.py` 通过，不能替代编译与真机验收。

## 静态验证
`python3 tools/test_round334_music_taste.py`：文案 17 条全覆盖、偏好编解码/候选歌手/评分加权、首次引导与入口接线、公告/文档、括号配平通过。