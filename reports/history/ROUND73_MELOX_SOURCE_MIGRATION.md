# Round73 — MeloX 源码审计与音乐模块迁移

日期：2026-11-03  
基线：清风工具箱 v2.2 Round72  
上游输入：用户上传的 `MeloX-main.zip`

## 1. 上游源码核验（以 ZIP 实际内容为准）

- SHA-256：`c97a6d01a9725f731a835ed0b9d47a889662cdeda4108593bec190bacf43c367`
- ZIP 共 1,399 个条目，其中 981 个 `.swift` 文件。
- 存在 `MeloX.xcodeproj`、`MeloXDesktop`、`MeloXWatch` 等 Xcode/Swift 目标。
- 未发现 `build.gradle`、`settings.gradle`、`AndroidManifest.xml` 或 Kotlin Android 源文件。
- 上游 README 明确说明项目面向 iPhone、iPad、Mac、Apple Watch，使用原生 SwiftUI；运行要求包括 Xcode 27.1、iOS/iPadOS 26、macOS 15、Swift 5。
- ZIP 未包含 `.git` 元数据，无法从该快照确认精确 commit SHA；本报告只标记为用户提供的 `main` 分支快照，不虚构版本号。

因此，之前把 `youshen2/MeloX` 称为 Android MeloX 0.7.1 的说法不正确，现以 ZIP 内容纠正。SwiftUI、AVFoundation、Core ML 和 Apple 系统扩展不能直接编译到清风的 Kotlin/Compose 工程。本轮实际做的是把可移植的歌词领域算法适配为 Kotlin，而不是把 Apple 工程伪装成 Android 模块。

## 2. 本轮从 MeloX 迁移/适配的内容

上游参考文件（原始版本保留在 `third_party/MeloX-reference/`）：

- `MeloX/Core/Lyrics/LyricParser.swift`
- `MeloX/Core/Lyrics/LyricModels.swift`
- `MeloX/Core/Lyrics/LyricVocalDurationEstimator.swift`

清风侧实际改造：

- `app/src/main/java/com/toolbox/allinone/media/LyricParser.kt`
  - 改为支持多个 LRC 时间戳、`[offset:]`、元数据行忽略和 LRC 行时长推算。
  - YRC 行时长与逐字片段都保留；逐字起点作为歌曲绝对时间存储。
  - 接受 YRC 音节标记中不同的元数据字段，不再硬编码只允许 `,0`。
  - 增加翻译/罗马音双轨解析、单调且有时间容差的歌词对齐。
  - 当主显示为 YRC、附加轨为 LRC 时，先通过原始 LRC 时间线匹配，再利用原文文本及窄时间窗口回填，降低因 YRC/LRC 时间头轻微偏差导致的译文错位。
  - 增加罗马音 YRC 逐字时间映射、YRC credits JSON 行、LRC 末行时长估算和二分查找当前行。
  - 保留旧 `parse()`、`parseYrc()` 和原 `LyricLine(timeMs, text, words)` 调用形式；新模型字段均有默认值。
- `app/src/main/java/com/toolbox/allinone/media/MediaPlayerScreen.kt`
  - 在线歌词入口统一走 `parseMerged()`，同时接入 API 已返回的 `translation` 和 `roman` 字段。
  - 增加罗马音显示开关；如果罗马音有逐字时间，也使用绝对播放头做高亮。
  - 修复原 UI 将绝对 YRC word start 与相对行进度比较的高亮错误。
  - 歌词行增加稳定 LazyColumn key。
- `app/src/main/java/com/toolbox/allinone/data/media/MediaPlaybackRepository.kt`
  - 对照 MeloX `PlaybackPersistence.swift` 的队列快照思路，为现有 Media3 队列增加当前播放进度持久化。
  - 队列/曲目切换/seek/pause 时更新快照；播放中每 5 秒只写入小型进度字段，避免每 500ms 重新序列化整个队列。
  - 恢复时通过 Media3 的 `setMediaItems(items, index, restoredPosition)` 恢复曲目和进度；若曲目时长已知，恢复点最多回退到结束前 1 秒。
  - stop 清理队列、索引和进度快照；独立 `setMedia()` 也会清除旧队列快照，避免重启时恢复到无关队列。
- `app/src/main/java/com/toolbox/allinone/media/MusicMineScreen.kt` 与 `app/src/main/assets/licenses/MeloX-GPL-3.0.txt`
  - 音乐“关于”页面明确标注歌词代码的 MeloX 来源和 GPL-3.0 许可。
  - 增加完整 GPL-3.0 文本查看对话框，并将许可证文本打包进 Android assets，便于用户在应用内查阅。

## 3. 本轮没有移植的内容

- 未移植 SwiftUI 页面、AVFoundation 播放引擎、Apple Watch、macOS 窗口管理、Live Activity、Core ML BeatNet 模型。
- 未移植 Text PV / PV Tool 模板、特效和资源。上游 README 明确这些内容来自独立 PV Tool，适用单独的 Non-Commercial License；不得用 MeloX GPL-3.0 替代其独立许可。
- 未将上游 `vendor/AudioStreaming` 或 `vendor/QRCode` 复制进 Android；其平台与依赖不适合当前 Android host。
- 尚未移植 MeloX 完整 duet-role parser、完整 TTML document parser、歌词多源抓取服务、音频 AutoMix、下载和 EQ 引擎。这些依赖额外模型、上游接口或 Apple 专属音频 API，后续应逐项适配而不是整目录复制。
- LX Music Mobile 源码 ZIP 本轮尚未上传，因此本轮没有声称迁移其源文件。Round72 中现有 LX 脚本网络传输适配仍是清风侧实现。

## 4. 许可证与分发风险

- MeloX 根目录 `LICENSE` 是 GNU GPL v3（不是“仅非商业”许可）。完整许可证副本位于 `licenses/MeloX/GPL-3.0.txt`。
- 本轮 Kotlin 歌词适配文件标记 `SPDX-License-Identifier: GPL-3.0-only`，保留 MeloX 项目来源及上游参考文件。
- 上游 README 对 PV Tool 单独标注 Non-Commercial License；本轮完全没有复制或使用该部分。
- 清风原根 `LICENSE` 是自定义 Source-available 协议，包含“禁止商用”等附加限制。GPLv3 不允许对 GPL 覆盖作品施加进一步限制。如果此 GPL 派生歌词实现与 Android 应用作为一个组合程序对外分发，不能仅靠把第三方许可放进子目录就当然解决冲突；通常需要把组合版本按 GPLv3 提供，或取得上游允许不同授权的书面许可。
- “项目作者本身不商业化”不等于 GPL 是 Non-Commercial License。GPL 允许符合条件的商业再分发。若仍要求禁止第三方商业使用，就不能把 GPLv3 当作实现该限制的许可。
- 本轮没有擅自删除或改写清风根 `LICENSE`，避免未经明确决定就放弃自有代码的现有限制。**因此本 Round73 包适合继续内部开发/测试，但公开分发 APK 或整个组合源码前，必须先解决整体授权兼容性，并检查第三方依赖 SBOM。**

## 5. 验证

- `tools/test_round73_melox_lyrics.py`：32/32 静态断言通过（含应用内来源披露及许可证可查阅性检查）。
- 所有 `tools/test_*.py`（包含本轮 Round73 测试）：37/37 通过；每个脚本单独执行，单项 15 秒超时保护。
- 使用 Kotlin 1.9.0 对 `LyricParser.kt` 做隔离编译，并以临时 `org.json` stub 运行 LRC 多时间标签/offset、YRC 逐字时间、翻译/罗马音匹配和 activeIndex 测试：通过。
- 当前容器无 Android SDK，未执行 `compileDebugKotlin`、APK 打包或 Android 真机播放验收。媒体仓库的 Media3 接口变更仍需由本地 Android 工具链最终编译确认。

## 6. 下一步建议

1. 对照 MeloX `PlaybackQueue.swift` 和清风 Media3 队列，补齐 shuffle order 的稳定保存/恢复及“下一首播放”插入顺序，并确保不绕过在线队列协调器。
2. 评估将 MeloX `LyricsStore`/`LyricSourceMerger` 的多来源优先级和来源质量策略移植到清风；再接入 TTML（若数据源确有 TTML）。
3. 待用户提供 LX Music Mobile ZIP 后，对比其真实 JS source loader、请求协议、解析器与现有 `LxJsEngine`，优先复用而不是重写。
4. 授权决策完成后，再补充应用内第三方许可展示、完整源代码交付说明和可再分发产物清单。
