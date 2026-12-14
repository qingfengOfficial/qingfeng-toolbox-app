# Round 6 音乐模块：在线切歌 + 胶囊导航专项整改

## 已修复

1. **在线下一首失效**
   - 根因：在线补链任务使用页面级 `rememberCoroutineScope`。播放页导航后，发现页/收藏页离开组合，后台补链可能被取消，Media3 队列长期只有当前 1 首。
   - 修复：新增 `MusicQueuePrefetcher`，使用进程级 `SupervisorJob + Dispatchers.IO`，并用 `playbackGeneration` 防止旧播放任务串入新队列。

2. **下一首按钮在补链期间跳到歌曲末尾**
   - 根因：播放器 UI 在 `queue.size <= 1` 时把“下一首”退化成 `seekTo(duration)`。
   - 修复：下一首统一调用 `MediaRepository.skipToNext()`；单曲/补链中的瞬间不再误跳结尾。

3. **Media3 队列瞬时状态不同步**
   - 修复：`skipToNext()` 优先按真实 `mediaItemCount/currentMediaItemIndex` 定位；队列末尾按队列模式回到首曲。

4. **重复补链可能重复加入歌曲**
   - 修复：`appendQueue()` 按 URI 去重，网络重试或多来源追加不会制造重复播放项。

5. **底部胶囊导航外框**
   - 移除音乐胶囊导航自身绘制的外部白色描边/方框高光，仅保留胶囊本体与柔和阴影。
   - 宽度改为响应式五等分，避免小屏横向溢出。

6. **底部悬浮层遮挡内容**
   - 音乐主页重新调整顶部/底部保护区：顶部 92dp，底部无迷你播放器 94dp、有迷你播放器 160dp。

## 进一步发现的设计风险

- 音乐模块存在多个页面自己创建 `Scaffold/TopAppBar`，与 `MusicHomeScreen` 的统一悬浮顶栏设计语言并不完全一致；目前未做大规模拆壳，以免一次性改动影响导航栈。
- 音乐顶栏、迷你播放器仍保留轻量玻璃高光边缘，与本轮底部胶囊的“无外框”策略并不完全一致，下一轮可统一成“内嵌高光 + 无外描边”。

## 构建验证

- 本包没有 `gradlew` 启动脚本，但包含 Gradle Wrapper JAR/配置；运行 Wrapper 时环境无法解析配置的腾讯 Gradle 镜像域名，因此无法在当前隔离环境完成 `compileDebugKotlin`。
- 已做 Kotlin 语法/括号平衡 smoke check；未发现本轮修改引入的 `expecting` / `unexpected tokens` 类解析错误。
