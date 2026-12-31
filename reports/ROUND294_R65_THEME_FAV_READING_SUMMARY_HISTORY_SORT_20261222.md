# Round294 · 清风工具箱 v2.6 R65 增强

日期：2026-12-22；版本：**2.6 / versionCode 26（不变）**

## 改动

1. **主题套装收藏**：`ThemePackFavorites` 本地存储；套装卡星标按钮；「收藏」筛选与空态；不修改主题导出格式。
2. **阅读统计**：`ReaderReadingStatsStore.longestStreak`；统计卡/热力图标题与 4 列指标展示最长连续；热力图「复制统计」纯文本摘要。
3. **最近播放**：`HistoryItem.playCount` 累加与旧数据兼容；排序（最近/最常/歌名/时长）；顶部累计播放次数与总时长汇总。
4. 公告、README、CHANGELOG、单测补充（`longestStreakFindsBestHistoricalRunAndIgnoresEmptyDays`）。

## 验证

- 见本轮 Release 编译/合并/打包日志与 APK 校验记录；DEX 字节检索确认新公告与中文文案。
- 未做：真机交互、Debug 全量编译/单测（4GB 机限制）、新截图渲染。

## 风险

- 播放次数仅对升级后的新播放累加，旧历史统一按 1 次起算（无法回溯历史次数），已在公告中说明。

## 构建与校验（2026-12-22）

- `:app:compileReleaseKotlin` 成功 3m 24s（`-Xmx1900m -XX:MaxMetaspaceSize=384m`）。
- `:app:mergeDexRelease` 成功 4m 21s（`-Xmx2000m`）。
- `:app:assembleRelease -x lintVitalAnalyzeRelease -x lintVitalRelease` 成功 3m 18s（`-Xmx1536m`）。
- 三包 aapt2：versionCode 26 / versionName 2.6 / targetSdk 35；apksigner 证书 SHA-256 `8252166e663f787f09aaa61a6319d19b42a533f4dd841b7e96d37dc0e1a6362d`。
- SHA-256：arm64 `62df7996ee177520512c560c480a7fc39018b03f3f5dd3c19894b53696cf3b3d`、universal `1368dc3c6c3fab39090f95003aa09f688cb68c1b3105ee3837329a1d48f95c28`、x86_64 `8662cce96d1d376e84d7b57fce7be76736cdcfea8debe4665af11bb970b97034`。
- DEX 字节检索命中 R65 公告标题与新增中文文案。
