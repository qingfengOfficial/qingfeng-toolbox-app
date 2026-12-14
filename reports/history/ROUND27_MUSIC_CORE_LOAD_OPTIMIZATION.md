# ROUND27 音乐核心加载链整改

## 本轮目标

围绕首播速度、下一首切换、音源配置、重复请求和坏 CDN 恢复，统一优化音乐播放热路径。

## 已修改

1. `MusicRequestCoordinator.kt`
   - 新增进程级同曲请求合并。
   - 相同 `songId + br + source` 的同时取链只执行一次，其余调用复用 Deferred。
   - 避免发现页、Mini Player、播放器、预取器重复打第三方接口。

2. `MusicUrlCache.kt`
   - 增加进程内 Hot Cache。
   - 热缓存命中无需再次读取 SharedPreferences。
   - 保持原 45 秒短 TTL，避免长期保存失效 CDN。

3. `MusicApiClient.kt`
   - 缓存命中不再额外进行 Range 网络探针。
   - 播放真正失败时由 `MediaPlaybackRepository` 删除缓存并重新取链。
   - 取链请求统一接入 `MusicRequestCoordinator`。

4. `MusicPlaybackResolver.kt`
   - 自动模式最多竞速健康排序后的前三个候选。
   - 单次竞速样本从 256KB 降到 32KB。
   - 竞速总兜底从 6 秒降到 3 秒。
   - 避免为了“选最快”产生大量额外 CDN 流量。

5. `MusicUrlProbe.kt`
   - 默认测速样本 32KB。
   - 默认超时 2.5 秒。
   - 仍保留 HTTP Range，不改变实际歌曲播放方式。

6. `MusicSourceHealthManager.kt`
   - 增加 `consecutiveFailures`。
   - 连续失败 2/4/5 次逐级冷却。
   - 成功后连续失败计数立即归零。
   - 健康排序同时考虑失败率、平均延迟和近期连续失败。
   - 旧 JSON 数据没有该字段时默认 0，保持兼容。

7. `MusicQueuePrefetcher.kt`
   - 第一批严格只解析下一首。
   - 下一首进入队列后才继续后台补下下首及后续歌曲。
   - 保留播放 generation 隔离，避免旧页面任务污染新播放。

8. `MediaPlaybackRepository.kt`
   - 真实播放失败后先删除对应 URL 缓存。
   - 同时清理用户指定源和 AUTO 缓存键。
   - 防止恢复流程再次拿到同一个坏 CDN URL。

## 播放链现在的顺序

搜索/点击
→ 热缓存
→ 同曲请求合并
→ 音源健康排序
→ JS/原生候选
→ 最多 3 个候选快速竞速
→ Media3 播放
→ 下一首单独优先预取
→ 后续歌曲后台补链

## 编译验证

本源码包没有 `gradlew` 可执行脚本，但包含 Gradle Wrapper JAR/配置。已直接调用 Wrapper 主类尝试 `:app:compileDebugKotlin`。

编译未进入 Kotlin 编译阶段，原因是当前环境无法解析项目原有镜像：
`mirrors.cloud.tencent.com` → `UnknownHostException`。

本轮没有修改 Gradle 镜像源，也没有声称编译成功。

另外使用本地 `kotlinc` 对修改文件进行了结构级检查；由于没有 Android SDK/项目依赖 classpath，会产生大量既有依赖缺失错误，因此不能替代完整 Android 编译。

## 真机重点回归

- 连续快速点击不同歌曲
- 发现页 → 歌曲 → 播放器 → 下一首
- 当前歌曲播放到 70% 后观察下一首是否已准备
- 同一歌曲连续点击/重复打开页面
- 手动指定 QQ/酷我/网易云/JS 音源
- 某音源连续失败后是否自动降级
- CDN 已失效时是否能自动换源
- JS 音源卡顿时是否仍能走原生源
- 弱网下连续切歌
- 连续播放 10~20 首观察是否出现重复取链、队列污染或卡死
