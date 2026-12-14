# 清风工具箱 v2.2 · Round68 整改报告

**基线：** Round67 `清风工具箱_v2.2_Round67_阅读器视频与小组件交互升级_20261101.tar.gz`  
**日期：** 2026-11-01  
**本轮范围：** 阅读器章节预载、外挂字幕导入兼容、音乐歌词交互、小组件配置持久化。  
**工程边界：** 不修改 Gradle 镜像源、不升级依赖、不修改 AndroidManifest。

## 1. 本轮实际改动

### 1.1 阅读器：下一章轻量预载

- 在自定义书源章节接近末尾（当前页面位置达到章节可滚动范围约 72%）且用户继续向前翻页时，尝试预载紧邻的下一章。
- 只允许一个下一章预载任务处于活动状态；调用既有 `ReaderBookSourceEngine.readChapter()`，由书源仓库已有的正文缓存保存结果，不把第二份正文长期放入 Compose 状态。
- 仅在系统判断为非计量网络时预载；移动数据/计量网络不自动执行，减少用户流量消耗。
- 用户真正打开对应下一章时，等待同一目标的预载任务结束，再走正常读取路径，从而复用内容缓存。
- 离开阅读器时取消预载协程。注意底层同步 HTTP 读取受现有连接/读取超时与响应体上限约束；协程取消不应被理解为可立即中断底层 socket。
- 为 `ReaderBookSourceEngine` 增加 `AutoCloseable`，单次章节读取/预载在 `finally` 中关闭 QuickJS 引擎；阅读中心退出组合时也关闭其长期复用引擎，避免预载和反复打开章节累积 HandlerThread/JS 上下文。

### 1.2 视频：外挂字幕导入增强

新增 `media/SubtitleFileImporter.kt`：

- 单文件最大 2 MiB，分块有界读取；空文件和超限文件明确拒绝。
- 支持 UTF-8 BOM、UTF-16 LE/BE BOM；无 BOM 内容先用严格 UTF-8 解码，失败后回退 GB18030（不可用时回退 GBK）。
- 统一 CRLF/CR 换行并转换为 UTF-8 缓存副本。
- 按文件扩展名/MIME/内容识别 SRT、VTT、ASS、SSA，并做基础时间轴/结构校验。
- 缓存采用字幕内容 SHA-256 命名，最多保留 12 个文件、总量 12 MiB。
- 读取与转换在 `Dispatchers.IO` 执行；若读取期间切换了当前视频，旧字幕结果会被丢弃，不附加到新视频。
- 当前仍是外挂字幕文件导入，不代表已实现所有编码/格式/复杂 ASS 样式的设备兼容性；需真机检查 Media3 实际解码效果。

### 1.3 音乐：歌词浏览模式完善

- 用户手动拖动歌词列表时暂停播放位置自动跟随，避免列表抢回当前行。
- 增加“恢复跟随”入口。
- 增加译文显示/隐藏开关，原文、逐字歌词和译文仍按既有时间轴同步。

### 1.4 小组件：配置原子提交

- 新增 `WidgetConfigStore.saveConfiguration()`，将 route、style、theme、visibleFields 写入同一个 SharedPreferences Editor。
- 配置页保存完整配置后才刷新 RemoteViews，减少中途状态只写入一部分的风险。
- 旧的独立保存方法保留，以兼容固定小组件回调等现有入口。

## 2. 本轮文件变更

相对 Round67 基线：

- 修改 7 个既有 Kotlin 文件：`ReaderScreen.kt`、`ReaderBookSourceRepository.kt`、`ReaderHubScreen.kt`、`VideoCenterScreen.kt`、`MediaPlayerScreen.kt`、`WidgetConfigStore.kt`、`WidgetConfigActivity.kt`。
- 新增 1 个 Kotlin 文件：`SubtitleFileImporter.kt`。
- 新增 1 个静态测试脚本：`tools/test_round68_subtitle_lyrics_widget_atomic.py`。
- 新增 Round68 回归日志与报告文件。
- 未删除既有文件。

## 3. 静态验证

- `tools/test_*.py`：32/32 脚本退出码 0。
- 显式 PASS：510；FAIL：0。
- Round68 新增专项：25/25。
- 阅读/视频 UI 专项：11/11。
- 安全源码专项：17/17。
- XML：151/151。
- Kotlin 文件扫描：379 个。
- 导航目标：76 个，无重复。
- Android 资源引用：157 个，无未解析。
- 质量门禁：0 errors / 0 warnings。

## 4. 未完成和验收边界

1. 本轮没有执行 `compileDebugKotlin`、`assembleDebug` 或 APK 安装。
2. 未在真机上验证 SRT/VTT/ASS/SSA 与 UTF-8/UTF-16/GB18030 编码组合的 Media3 解码表现。
3. 阅读器下一章预载仅在非计量网络触发；同步 HTTP 在协程取消后可能受连接/读取超时约束而继续一段时间，不能宣传为硬中断。
4. 歌词手动浏览/自动跟随仍需在不同屏幕尺寸和无障碍操作下验证。
5. 小组件配置原子提交已通过源码静态检查，仍需验证 Launcher 添加、重配置和进程重启后的持久化行为。
6. 全工程未完成真机 60/90/120Hz 帧时间测试。

**结论：** Round68 完成了上述源码调整和静态回归，但不等价于编译通过或真机验收。建议在 Android Studio 执行 Kotlin 编译后，优先实测字幕导入、书源章节切换、歌词手动浏览和桌面小组件配置恢复。
