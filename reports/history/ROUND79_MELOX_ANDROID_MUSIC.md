# 清风工具箱 v2.2 · Round79 MeloX-Android 音乐增强

日期：2026-11-05  
基线：Round78 流畅度专项优化包  
上游：用户上传的 `MeloX-Android-main.zip`（lladlam/MeloX-Android 0.7.1，Kotlin + Compose + Media3，GPL-3.0）

## 1. 差距分析（清风 vs MeloX-Android）

此前 Round72–74 只能参考 Swift 版 MeloX，歌词解析（LRC/YRC/翻译/罗马音）与目录/榜单已适配。本轮有了 Android 版 Kotlin 源码，对照音乐模块后确认：

| 能力 | 清风现状 | MeloX-Android | 本轮 |
|---|---|---|---|
| 均衡器 | 无（无任何 `audiofx`） | 10 段 + 预设 + 前级增益 | **已移植** |
| 多源歌词兜底 | AMLL → LX → 网易云直连/API | 另有 LrcLib、本地歌词绑定、TTML/QRC/KRC/Lyricify 解析 | **LrcLib 已移植**，其余未做 |
| 占位歌词识别 | 无 | “纯音乐/暂无歌词”不阻断兜底 | **已移植** |
| 定时关闭、倍速、播放模式、队列续播 | 已有 | 已有 | 无需移植 |
| 状态栏/锁屏歌词（SuperLyric、ColorOS）、悬浮歌词、画中画歌词 | 无 | 有 | 未做 |
| 输出设备选择、AutoMix、USB 独占、LAN/DLNA、一起听、识曲 | 无 | 有 | 未做（体量大或依赖原生/特殊权限） |

## 2. 实际改动

- 新增 `media/MusicEqualizer.kt`：`MusicEqualizerPreferences`（SharedPreferences `music_equalizer`）、`MusicEqualizerController`（系统 `Equalizer` 挂载、对数频率插值到设备原生频段、释放/失败降级）、`MusicEqualizerHub`（仓库与 UI 之间的桥）。
- 新增 `media/MusicEqualizerSheet.kt`：开关、预设 Chip、前级增益、10 段滑块；拖动结束才落盘并应用；编辑内置预设自动转为“自定义”。
- `MediaPlaybackRepository`：持有一个控制器，`onAudioSessionIdChanged` 与初始化时挂载，`release()` 中先释放再释放播放器。
- `MediaPlayerScreen`：「更多」面板新增“音效均衡器”入口；歌词加载末尾增加 LrcLib 兜底（仅在歌词为空或只有占位、且歌手已知时触发，命中才替换）。
- 新增 `media/LrcLibLyricsClient.kt`：标题清洗、带/不带时长两次查询、仅取 `syncedLrc`、6 秒超时、512 KiB 响应上限、64 条 LRU（含未命中）；`LyricPlaceholders` 占位识别。
- 文档：`THIRD_PARTY_NOTICES.md` Round79 小节、`PRIVACY.md`、`docs/release/VERSION_2_2_CHANGELOG.md`、`reports/MASTER_VALIDATION_INDEX.md`；上游参考文件置于 `third_party/MeloX-Android-reference/`。

## 3. 验证

- `tools/test_round79_melox_android_music.py`：36/36。
- `tools/qf_quality_gate.py`：错误 0、警告 0；全部既有 `tools/test_*.py`、安全与阅读/视频回归退出码 0。
- 未执行：Gradle/Kotlin 编译（本环境无 kotlinc、无 Android SDK、无外网）、APK、真机。新增 Kotlin 代码仅经人工复核与静态断言，**应在本地先编译再验收**。

## 4. 已知限制与风险

- 系统 `Equalizer` 在部分蓝牙 A2DP、USB 或厂商输出上可能无效；这是平台限制，界面已提示。
- LrcLib 命中依赖标题/歌手匹配；无歌手的本地歌曲不会触发兜底，仍走原有手动选择流程。
- 授权：MeloX-Android 为 GPL-3.0，新增文件均带 SPDX 与来源声明；根目录自定义限制性 `LICENSE` 与 GPL-3.0 的组合分发冲突（Round72/73 已记录）仍未解决，本轮未改动根授权。

## 5. 后续候选（按价值/成本）

1. 状态栏歌词发布（`SuperLyricPublisher`、`ColorOsLyricsPublisher` 约 350 行，体量小）。
2. 本地歌词文件绑定 + TTML/Lyricify 解析（`LyricFileParser`、`TtmlLyricsParser`）。
3. 播放输出设备选择器（Media3 `setPreferredAudioDevice`）。
