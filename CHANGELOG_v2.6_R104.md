# 清风工具箱 v2.6 · R104 变更记录（2026-12-25）

## 主题：参考 Voyage 1.1.5 `music_taste_*`（9 条）+ `music_onboarding_*`（8 条）落地「推荐偏好与首次引导」

### 新增
- `media/MusicTasteText.kt`：9 条 `music_taste_*` 文案常量。
- `media/MusicOnboardingText.kt`：8 条 `music_onboarding_*` 文案常量。
- `media/MusicTaste.kt`
  - `MusicTasteSettings`（喜欢的歌手、喜欢的语种、引导完成标记、更新时间）与 `sanitized()`。
  - `MusicTasteRules`：`qf_music_taste` 存储键、候选歌手汇总（来自最近播放、本地曲库与收藏）、合并到每日推荐偏好（避开已屏蔽歌手）、已选歌手/语种摘要、校验规则。
  - `MusicTasteStore`：JSON 读写（`commit()`）、`markOnboardingDone`。
- `media/MusicTasteSheet.kt`：首次引导与偏好设置面板（多选喜欢的歌手/语种、跳过、完成保存、打开听歌画像/偏好数据入口、保存失败提示）。

### 增强
- `media/MusicDailyPicks.kt`：新增 `DAILY_LANGUAGES`、`DailyPreferences.likedArtists/likedLanguages` 与 JSON 编解码；`inferDailyLanguage` 按标题/歌手/专辑关键词估算语种；推荐评分加入喜欢的歌手与语种加权；`MusicDailyStore.save` 改为 `commit()` 并返回 `Boolean`。
- `media/MusicDailyScreen.kt`：首次进入且未完成引导时自动打开引导面板；新增「推荐偏好」入口与画像卡片；清除听歌记录与学习结果时保留并重新合并推荐偏好。
- `media/MusicMineScreen.kt`：新增「推荐偏好」入口与面板挂载；从最近播放与收藏生成候选歌手。

### 边界与未做
- 语种仅按标题/歌手/专辑关键词估算，不做音频声学识别；偏好只保存在本机 SharedPreferences，不联网、不接入在线推荐服务。
- 首次进入每日推荐自动弹出引导；跳过即标记完成但不清空已选偏好。
- 不新增工具（工具中心仍 125 项）、依赖、权限、Service、资产；未复制 APK 代码或资源，未接入参考在线接口；版本仍为 2.6 / versionCode 26。
- 本轮**未运行 Gradle 编译 / 测试 / 打包**，静态核对（`tools/test_round334_music_taste.py`）不能替代编译与真机验收。