# Round83 音乐韧性整改记录

基线：清风工具箱 v2.2 Round82

## 本轮修改

1. `MusicNetworkPolicy.hasValidatedInternet()` 新增 Android 网络验证判断：同时要求 `NET_CAPABILITY_INTERNET` 与 `NET_CAPABILITY_VALIDATED`。`canUseOnline()` 在网络尚未验证（例如 Wi-Fi 门户认证页、系统正在验证网络）时返回 false，从而阻止自动取链、预取、封面和歌词请求反复超时；Wi-Fi-only 策略仍然生效。
2. `MediaPlayerScreen` 的 LrcLib 逐行歌词兜底不再用 `runCatching` 吞掉协程取消。切歌或离开页面导致任务取消时，`CancellationException` 现在会继续向上传播；普通服务异常仍按“歌词未命中”处理，不影响播放器主流程。
3. 新增 `tools/test_round83_music_resilience.py`，覆盖以上行为及关键音乐链路取消传播。

## 已执行验证

- Round83 resilience：8/8
- Round82 queue state：29/29
- Round80 LX chain truncation：25/25
- Round77 LX source chain：26/26
- Round76 LX runtime hardening：15/15

以上均为源码结构/脚本级验证，不代表 Android Gradle 编译、设备网络切换或真实第三方音源已完成验证。

## 未完成/限制

- 未执行 Gradle 编译和真机网络切换测试。
- captive portal / validated 网络能力判断需要在 Android 真机或模拟器上覆盖 Wi-Fi 门户认证、移动网络和离线切换。
- LrcLib 底层 `HttpURLConnection` 仍依赖 6 秒连接/读取超时；本轮修复了协程取消传播，但不宣称阻塞 I/O 可瞬间中断。

## 文件范围

- `app/src/main/java/com/toolbox/allinone/media/MusicNetworkPolicy.kt`
- `app/src/main/java/com/toolbox/allinone/media/MediaPlayerScreen.kt`
- `tools/test_round83_music_resilience.py`
