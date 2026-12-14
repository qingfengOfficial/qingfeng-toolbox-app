# Round 51 — 视频播放器与全局导航动画

日期：2026-10-24  
基线：Round50 阅读器、书源诊断与章节缓存

## 本轮改动

### 1. 全屏播放器返回行为

- 修正全屏状态下左上角返回键的语义：现在只退出全屏，保留当前视频及播放进度；关闭播放器仍从普通播放页的返回动作完成。
- 移除了右上角重复的“退出全屏”按钮，避免两个按钮执行同一动作；定时关闭入口收紧到右侧安全内边距。
- 保留系统 BackHandler 的行为：全屏时先退出全屏，普通播放页才保存进度并退出播放器。
- 清理不再使用的 `FullscreenExit` 图标导入。

### 2. 全局导航动画分层

- 普通内容页保留原有方向性滑动、淡入淡出及系统动效偏好。
- 进入/退出阅读器、视频中心、文件工具等全屏工作区时，切换为更短位移、受上限约束的过渡节奏，减少页面像卡片横向大幅推挤的感觉。
- 正向导航、返回导航分别处理位移方向；全屏工作区动画时长分别限制在 90–260 ms（进入）和 80–220 ms（退出），仍根据用户动效缩放值计算。
- 关闭系统动效时四类导航转场继续返回 `EnterTransition.None` / `ExitTransition.None`，没有新增常驻无限动画。

## 回归验证

- `tools/test_round51_video_navigation.py`：6/6 通过。
- `tools/test_video_player_layout.py`：12/12 通过。测试同步调整为验证新的“返回退出全屏”交互，而不是要求两个重复的退出按钮。
- `tools/test_reader_video_motion.py`：12/12 通过。
- 所有 `tools/test_*.py`：16 个脚本、223 项可见静态断言全部通过（详见 `ROUND51_STATIC_TEST_LOG_20261024.txt`）。
- `tools/qf_quality_gate.py`：143/143 XML 解析；74 个 destination 声明无重复路由；135/135 资源引用可解析；0 错误、0 警告。
- `tools/qf_security_regression_check.py`：17/17 通过。
- `./gradlew :app:compileDebugKotlin --offline` 未能启动编译器：Gradle Wrapper 仍需下载 `gradle-8.11.1-all.zip`，当前环境解析 `mirrors.cloud.tencent.com` 失败（`UnknownHostException`）。本轮未改 Gradle 镜像源。

## 验收边界

本轮目前通过源码级回归、资源/路由静态检查和安全静态检查；由于 Gradle 发行包在当前环境不可获取，**不能宣称 Kotlin 编译、APK 打包或 Android 设备播放测试已通过**。全屏返回语义和动画曲线仍应在模拟器/真机上体验验证，尤其是不同屏幕尺寸和系统导航模式。
