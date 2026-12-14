# 清风工具箱 v2.2 · Round71 音乐链路与信息列表专项整改

**基线源码：** `清风工具箱_v2.2_Round70_取链单轮化设计修复_20261103.tar.gz`  
**日期：** 2026-11-03  
**性质：** 音乐模块专项增量整改；复用现有 Media3、QuickJS/LX 音源适配层和播放队列，不另造播放器或脚本引擎。

## 1. 参考项目与许可证边界

### LX Music Mobile
- 参考其多平台音源适配、LX JavaScript 音源协议、搜索/播放链路解耦和跨来源结果处理思路。
- 上游仓库标注 Apache-2.0；但项目主体是 React Native/Redux，不能直接合并进清风工具箱的 Kotlin/Compose 页面和状态层。
- 清风工具箱现有 `LxRuntime` / `LxMusicResolver` 已具备 LX 兼容脚本运行与多源搜索/取链入口，本轮继续复用，不重复实现 JS 音源引擎。

### MeloX Android
- 参考其 Kotlin + Jetpack Compose、Media3/ExoPlayer、媒体会话、LX 兼容脚本和音源 HTTP 隔离通道的架构方向。
- 截至 2026-11-03，可查到的 Android 版本记录为 0.7.1（2026-10-27）；该版本记录特别提到第三方音源隔离 HTTP 通道、重定向与 Range 请求、LX 脚本 QuickJS 线程等待等问题修正。这些点用于指导后续网络层审查，本轮没有把 MeloX 的 HTTP 客户端或脚本执行器再复制一遍。
- 上游 Android 项目为 GPL-3.0；清风工具箱根目录采用自定义限制性源码授权协议。本轮没有复制或移植 MeloX 的 GPL 源码，只吸收可独立实现的架构经验，避免改变本项目整体分发许可证义务。
- 当前环境无法直接 `git clone` GitHub 完整仓库；参考核对基于可访问的仓库 README、目录/许可证信息与版本记录，不声称已完成全量源码逐文件比对。

## 2. 本轮修复与增强

### 2.1 P0：多音源回退探测预算
- `MusicPlaybackResolver.probeCandidates()` 原先把全部剩余预算交给首批 `fullWinner.await()`。
- 首批坏源或慢源可能耗尽总预算，虽然后续候选仍在列表中，却没有机会启动，削弱多音源回退能力。
- 改为每批最多等待 2.7 秒，仍受同一总 deadline 约束；首批无可用完整版时继续启动下一批候选。
- 保留并发数量上限、音源健康排序、试听片段拒绝和“优先完整曲目”的既有策略。

### 2.2 P1：共享取链请求生命周期
- 原先第一个页面等待者取消时，会在 `finally` 中提前移除共享 Deferred；底层请求仍可能运行，后续页面因此重复发起相同取链。
- 改为 `CoroutineStart.LAZY` 注册后再启动；完成回调按 key + Deferred 实例移除；单个等待者取消只取消自己的 await，不提前拆掉仍在执行的共享任务。
- 共享任务保留 20 秒硬 TTL，异常向上转成 null，`CancellationException` 仍正常传播。

### 2.3 P1：签名播放地址缓存时间可信度
- 热缓存、持久化缓存、缓存清扫统一使用同一个 `isFresh()` 判断。
- 保存时间为 0、未来时间戳、已超过 45 秒 TTL、JSON 损坏的条目都不会继续作为有效播放地址。
- 缓存清扫会同时删除热缓存和 SharedPreferences 中的异常/过期键，避免设备时钟回拨后旧 CDN 地址被延长寿命。

### 2.4 P1：搜索请求代际与过期列表
- 搜索和实时联想分别使用 generation token；新关键词、新音源、新搜索类型开始后，旧响应不再覆盖新页面状态。
- 下拉刷新产生的联想请求也受代际和 query 双重约束，避免刷新结果覆盖用户刚输入的新关键词。
- 空结果提示区分“没有结果/当前音源不可用”，播放失败提示不再声称系统仍在暗中继续尝试。

### 2.5 P2：歌曲信息列表可读性
- 搜索结果行显示：封面、歌名、歌手、专辑、来源标识、音质标签和实际时长。
- 歌单详情行显示真实曲目时长；未知时长显示 `--:--`，不伪造时长。
- 专辑/歌手/歌单检索目前仍使用网易云兼容目录接口，页面在选择其它音源时明确显示范围说明，避免误以为该类目录检索已跟随 QQ/酷狗/酷我等来源。

## 3. 修改文件

- `app/src/main/java/com/toolbox/allinone/media/MusicPlaybackResolver.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicRequestCoordinator.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicUrlCache.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicSearchScreen.kt`
- `app/src/main/java/com/toolbox/allinone/media/PlaylistScreen.kt`
- `tools/test_round71_music_chain_lists.py`

未增加 Gradle 依赖，未更换仓库镜像源，未升级 Media3/Compose/Kotlin/QuickJS 版本；未新增第二套播放器、下载引擎或 JavaScript 运行时。音乐/阅读/视频独立主题约定不变。

## 4. 静态回归验证

- `tools/test_*.py`：35 个脚本全部通过。
- Round71 新增专项：18/18 条静态断言通过。
- 本轮重点复跑：音乐播放/天气/闹钟回归 31/31、音乐账号中心 21/21、歌单批量下载 22/22、音乐小组件 Round56 23/23、Round57 17/17、歌词与字幕 Round68 28/28、分页/队列/轨道 Round69 25/25、Round70 23/23。
- 上述均为源码静态检查，不等同于 Kotlin 编译或设备运行通过。

## 5. 尚未完成的验收

- 当前执行容器没有配置 Android SDK、Gradle wrapper distribution 或本机 Gradle，因此本轮没有运行 `compileDebugKotlin` / `assembleDebug`。
- 未安装 APK、未做真机音源请求/网络切换/锁屏/蓝牙耳机/车载媒体会话验收。
- 多音源候选探测仍依赖上游音源 URL 的可用性、HTTP 响应头和设备网络环境；应在实际设备上验证坏源连续回退、试听片段拒绝、快慢源竞争和连续下一首。
- 目录类型检索暂未扩展为跨平台统一搜索；当前 UI 已明确其网易云兼容接口范围，不展示虚假的跨平台能力。
