# Round85 — 音乐网络续播、LX 兼容矩阵与日志诊断中心

日期：2026-11-07  
基线：清风工具箱 v2.2 Round84  
参考方向：此前已适配的 LX Music 多来源候选/音质能力协商/失败后继续回退结构。

## 本轮完成

### 1. 断网后安全续播
- `MediaPlaybackRepository` 注册 Android 默认网络回调，只在 `NET_CAPABILITY_INTERNET + NET_CAPABILITY_VALIDATED` 均满足时考虑恢复。
- `WIFI_ONLY` 策略另外要求回调网络具备 `TRANSPORT_WIFI`，不会在蜂窝网络上绕过用户策略。
- 在线播放错误发生在网络未验证状态时，保留是否需要恢复播放的意图；系统验证网络恢复后复用唯一的 `attemptOnlineRecovery` 链路重新取链，并继续受原有单曲次数上限、播放代次、队列索引与 URL 变化检查保护。
- 手动暂停、停止、切换单曲/队列项、释放播放器时，清除等待网络恢复的意图；旧曲目的网络回调不能误恢复新曲目。
- 播放器释放时注销 NetworkCallback，避免持有 Context/Repository 的监听器泄漏。

### 2. LX 脚本能力矩阵
- 增加 `LxRuntime.inspectCompatibility`，逐个检查已启用脚本的初始化握手与元数据：源名称/版本、平台 ID、`musicUrl` / `lyric` / `pic` 动作和已声明音质。
- 能区分脚本文件不可读、引擎初始化失败、引擎池容量限制、握手无源清单、无音乐类型源、不支持播放取链和可参与播放等状态，并记录检查耗时。
- 矩阵不主动调用搜索或 `musicUrl` 取链；但自定义 JS 的顶层初始化代码由脚本自身决定，可能有其自带副作用。不能将声明能力等同于上游服务器实时可用。
- 修复 `LxJsEngine.init` 用 `runCatching` 包裹整个挂起初始化导致取消被吞掉的问题；现在显式重新抛出 `CancellationException`。

### 3. URL 探针取消与资源释放
- `MusicUrlProbe.isPlayable` 与 `probeWithLength` 不再将协程取消转换成普通不可播放结果。
- HTTP 连接统一在 `finally` 中断开；探测下载循环检查协程活动状态与单调时钟截止时间。
- 对 Range 预检的 416 响应保留旧兼容语义，不因尝试读取空响应流将其错误判为不可播。

### 4. 日志诊断中心
- 运行日志增加 Trace ID、歌曲、音源、阶段关键词搜索；提供全部/错误/警告/Trace 筛选、刷新与复制当前筛选结果（最多 600 条）。
- 诊断快照增加网络类型与系统验证状态；音源健康卡片增加连续失败次数和最近失败分类。
- `MusicSourceHealthManager` 持久化最近失败分类，失败原因统一脱敏并限制长度。
- 日志读取同时包括当前文件和 `.1` 轮转文件；`clear()` 将删除操作放入单线程写队列，保证排在此前日志写入之后，避免待写任务把旧日志重新写回。

## 验证

- 20 个历史/新增专项测试脚本全部通过。脚本内静态断言共 416 项；Round76 纯 Kotlin 领域断言另为 14/14。
- Round85 网络恢复/LX 能力矩阵：18/18。
- Round85 诊断中心/日志：9/9。
- Round84 Trace/隐私/取消回归：25/25。
- 全工程离线质量门禁：151/151 XML 解析，388 个 Kotlin 文件静态扫描，78 个导航目的地、重复 0，157 个资源引用、未解析 0，错误 0 / 警告 0。
- 安全源代码回归：17/17。
- MusicLogSanitizer 纯 Kotlin 冒烟：6/6（独立 kotlinc 编译并运行）。

## 未完成与限制

- **Android Gradle 编译未完成。** 执行 `:app:compileDebugKotlin` 时 Wrapper 下载 `https://mirrors.cloud.tencent.com/gradle/gradle-8.11.1-all.zip` 返回 `UnknownHostException`。保留原有腾讯镜像，没有私自更改仓库源。当前容器也没有 Android SDK。
- 没有在真机导入实际 LX 音源并联网验证 128k/320k/FLAC、403/404/429/5xx、Token 过期、DNS/TLS 错误、CDN 失效和网络切换。兼容矩阵只读 JS 握手声明，不代表远端服务端实际提供这些规格。
- 没有执行播放器后台/锁屏/蓝牙/扬声器的物理设备续播测试。

## 修改文件

- `app/src/main/java/com/toolbox/allinone/data/media/MediaPlaybackRepository.kt`
- `app/src/main/java/com/toolbox/allinone/media/LxRuntime.kt`
- `app/src/main/java/com/toolbox/allinone/media/LxJsEngine.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicUrlProbe.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicDiagnostics.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicSourceHealthManager.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicLog.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicMineScreen.kt`
- `tools/test_round85_network_recovery_and_lx_matrix.py`
- `tools/test_round85_music_diagnostics_center.py`
- `README.md`、`reports/MASTER_VALIDATION_INDEX.md`
