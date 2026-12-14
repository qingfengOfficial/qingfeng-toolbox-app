# Round82 音乐队列状态一致性与歌曲信息面板整改

日期：2026-11-06  
基线：清风工具箱 v2.2 Round80（LX 取链防截断 / IAE 防护 / FocusRequester 修复）

## 本轮审计发现

1. 在线队列补链按多个候选并发解析时，失败候选会被过滤，但当前歌曲 ID 原先仍登记为 `candidateSongs.first()`。随机播放下若首个候选失败、后一个成功，歌曲 ID 与实际播放 URI 会错位，后续下一首可能从错误位置继续。
2. 下一首补链任务通过 `runCatching` 包裹挂起取链，可能吞掉 `CancellationException`。用户连续点下一首或重新建立队列时，旧任务可能继续消耗请求并尝试写队列。
3. 队列模型缺少专辑字段，Media3 状态切歌、保存队列和恢复队列均无法完整恢复专辑信息。
4. Media3 切歌时空音源/音质标签会继承上一首的值，导致本地歌曲或未标注曲目显示错误的前一首来源。
5. 播放器已有实际音源/音质状态，但没有独立、完整的歌曲信息查看入口。

## 实际修改

### 队列与并发

- `MusicOnlineQueueCoordinator` 改用递增请求序号隔离旧请求；新请求会取消旧 Job。
- 补链任务采用 Lazy 启动，先登记 `activeJob` 再启动，避免任务立即执行与任务引用写入发生竞态。
- 对现场补链和后台预取的挂起取链显式重新抛出 `CancellationException`，并在取链前后及写入队列前检查协程活动状态和请求序号。
- 候选取链结果保留 `OnlineSong` 与 `QueueSong` 的关联；当前歌曲 ID 以 Media3 实际播放 URI 对应的成功候选为准，失败候选不会再污染当前 ID。
- 写入队列前继续核对 `playbackGeneration` 和当前 URI，防止旧播放会话追加到新队列。
- 当前 URI 映射到的歌曲 ID 只有存在于已登记在线列表时才采用，否则退回登记 ID。

### 元数据完整性

- `QueueSong` 增加默认空值的 `album` 字段，现有调用点保持兼容。
- 在线首播、后台预取和现场补链均传递专辑名。
- Media3 初始队列状态、切歌状态及恢复队列状态均恢复专辑名。
- 队列 JSON 持久化写入 `album`，旧版本队列缺少该字段时安全回退为空字符串。
- 切歌时直接写入该曲目的来源/音质标签，不再继承前一首的旧值。

### 播放器信息展示

- 播放器顶栏增加歌曲信息入口，并保持标题居中布局。
- 新增信息面板，展示歌曲名、歌手、专辑、播放状态、实际命中音源、实际音质、当前进度、队列位置、媒体格式和服务主机。
- 在线网络信息展示网络策略及近似流量估算，并注明实际流量会受码率、缓存和网络情况影响。
- 不显示完整播放 URL 或签名参数，仅展示主机名。

## 验证结果

- Round82 新增专项静态回归：**29/29 通过**。
- 本轮修改后重新执行的音乐相关历史回归：
  - Round44：21/21
  - Round45：22/22
  - Round71：18/18
  - Round73：32/32
  - Round74：27/27
  - Round76：15/15（其中 Kotlin domain assertions 14/14）
  - Round77：26/26
  - Round79：36/36
  - Round80：25/25
- 完整历史静态测试目录在本轮曾批量执行：Round41–Round75 均通过；Round76–Round80 随后拆分单独执行均通过。由于一次性批量执行触发时限，未把超时记录当成测试失败。

## 未声称完成的验证

- 本轮没有运行 Android Gradle 编译，也没有在真机上实测第三方音源登录态、CDN 防盗链、运营商网络和蓝牙切歌行为。
- 所有回归均为仓库内静态/脚本级检查；编译和真机验证仍需在具备 Android SDK 与实际音源环境的机器完成。

## 变更文件

- `app/src/main/java/com/toolbox/allinone/media/MediaModels.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicPlaybackController.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicQueuePrefetcher.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicOnlineQueueCoordinator.kt`
- `app/src/main/java/com/toolbox/allinone/data/media/MediaPlaybackRepository.kt`
- `app/src/main/java/com/toolbox/allinone/media/MediaPlayerScreen.kt`
- `tools/test_round82_music_queue_state.py`
