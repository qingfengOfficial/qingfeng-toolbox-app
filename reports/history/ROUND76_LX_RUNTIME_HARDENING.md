# Round76 — LX 音源运行时可靠性加固

日期：2026-11-04  
基线：`清风工具箱_v2.2_Round75_LX音源链路成熟源码适配_20261103.tar.gz`

## 本轮目标

在 Round75 已有 LX 音源适配基础上，修复真实上游兼容细节、音源能力误判、QuickJS 线程交接、计时缓存和日志等级缺口。保持清风现有 Compose / Media3 播放链路，不引入 LX 的 React Native 应用运行时，也不把 MeloX 的 iOS UI 当作 Android 代码直接移植。

## 源码变更

1. **音质标签兼容**（`LxQualityPolicy.kt`）
   - 增加 `flac32bit` / `flac32` 到 `flac24bit` 的兼容归一，匹配 LX 上游对旧标签的映射行为。
   - 统一大小写与空格、下划线、连字符分隔符。
   - 对未知质量标签继续返回未识别，不把未知编码猜成无损。

2. **脚本播放能力过滤**（`LxRuntime.kt`）
   - 取链前检查握手源的 `type=music` 和 `actions`。
   - `actions` 非空时必须声明 `musicUrl`；仅声明歌词或封面能力的源不再误送入播放器取链。
   - 对旧版或非标准脚本的空 `actions` 保留兼容路径。
   - 可选音质只从具备播放地址能力的源读取。

3. **QuickJS 线程交接可靠性**（`LxJsEngine.kt`）
   - 使用 `CountDownLatch` 替代非同步的局部完成标记与 `wait/notify` 交接，保证工作线程结果对等待线程可见。
   - 保留有界等待；处理 Handler 拒绝派发、超时和线程中断。
   - 脚本指纹改为 SHA-256，降低仅用 `hashCode + length` 引起的碰撞风险。
   - 初始化等待期限改用单调时钟。

4. **冷却与缓存计时**
   - 主机 429 冷却和脚本内容缓存 TTL 统一采用 `SystemClock.elapsedRealtime()`，避免系统时间被校准后造成冷却/缓存提前或延后失效。
   - 冷却表达到容量上限时，淘汰最早到期项，而不是任意淘汰一项。

5. **日志级别完整性**（`MusicLog.kt`）
   - 增加 `MusicLog.w()`，并真正写入 Android Warning 日志等级，修复已有调用点缺少成员定义的问题。

6. **回归测试**
   - 更新 Round75 断言以匹配能力过滤后的音质协商入口。
   - 新增 `tools/test_round76_lx_runtime_hardening.py`，覆盖别名归一、未知标签、`musicUrl` 能力门禁、空 actions 兼容、线程同步、脚本指纹、冷却淘汰、Warning 日志与单调时钟。

## 验证结果

本轮实际执行的定向检查：

| 检查 | 结果 |
|---|---:|
| Round71 音乐链路与列表回归 | 18/18 通过 |
| Round72 LX HTTP 传输回归 | 13/13 通过 |
| Round73 MeloX 歌词与续播回归 | 32/32 通过 |
| Round74 专辑/歌手/榜单目录回归 | 27/27 通过 |
| Round75 LX 适配回归 | 9/9 通过 |
| Round76 本轮静态断言 | 14/14 通过 |
| Round76 Kotlin 独立领域断言 | 14/14 通过 |
| 全工程离线静态质量门禁 | XML 151/151；Kotlin 文件扫描 383；路由 78、重复 0；资源引用 157、未解析 0；错误 0、警告 0 |
| 安全源代码回归 | 17/17 通过 |

Round76 的 Kotlin 领域测试实际使用 `kotlinc` 编译 `LxQualityPolicy.kt` 与 `LxMusicMatching.kt`，并执行断言；这不是 Android App 全模块编译。

## 未完成 / 验收边界

- 本轮环境 `ANDROID_HOME` 和 `ANDROID_SDK_ROOT` 均未配置，且没有可用的系统 `gradle` 命令；因此没有完成 Android Gradle 全工程编译、APK 生成或模拟器/真机播放验收。
- Round75 的既有验证记录也注明当时 Gradle Wrapper 下载受镜像域名 DNS 失败影响。本轮不将旧记录误写成本轮重新编译结果。
- 未完成真实第三方音源脚本握手、真实 429/Retry-After、不同 CDN/重定向/分块响应、蓝牙输出与后台切歌等设备网络验收。
- 现有脚本回归是定向测试；没有声称本轮 39 个历史测试脚本全部跑完。
- MeloX 与 LX 的第三方许可和声明边界沿用 Round74/Round75 的清单；本轮没有将上游源码改成可任意再分发的声明。

## 下一步建议

用户本地 Android SDK 可用后，先执行项目既有 `./gradlew :app:compileDebugKotlin`，再执行 `./gradlew :app:assembleDebug`。安装后重点验证：导入 LX 脚本、`flac32bit` 音质协商、仅 lyric/pic 的源不参与播放、429 冷却恢复、连续切歌与后台恢复。实际接入过程中若有脚本元数据样本，应按真实 `type/actions/qualitys` 做兼容测试。
