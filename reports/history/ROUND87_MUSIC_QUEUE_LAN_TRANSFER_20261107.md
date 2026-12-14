# Round87 — 音乐队列完善与局域网快传升级

日期：2026-11-07  
基线：Round86 音乐统一音源调度器源码包  
范围：音乐播放器队列体验；文件快传的目录、时间戳、网络选择、吞吐、多设备、APK 与文本消息。

## 1. 音乐播放器

- 播放队列新增“清空并停止”二次确认，确认后复用播放器 `stop()`，清除 Media3 队列及持久化续播快照。
- 保留长按拖动排序、上下移动、单曲移除 3 秒撤销。
- 逐字歌词继续使用 `withFrameNanos`，按显示帧节奏推进 YRC/QRC 时间轴；普通 LRC 使用 100ms 插值；手动拖动歌词列表时暂停自动跟随。
- 修正历史回归脚本中歌词刷新周期断言，使其与实际 100ms 实现一致；未为了迎合旧断言改变播放器计时行为。

## 2. 文件快传整改

### 2.1 文件夹与时间戳
- 使用系统 SAF `OpenDocumentTree` 选择文件夹，递归读取 DocumentsContract 子文档；最多收集 20,000 个文件，深度上限 32。
- 将相对目录和源文件修改时间放入文件元数据；接收端清洗相对路径并写入 `Download/QingfengShare/<目录>`，MediaStore 可写时设置 `DATE_MODIFIED`。
- 保留所选根目录名称和子目录结构。当前实现传输含文件的目录结构；空文件夹没有单独目录条目，不保证还原。时间戳恢复属于尽力而为，具体受 SAF provider / MediaStore 实现限制。

### 2.2 网络选择与热点复用
- 不再只依赖 `WifiManager.connectionInfo.ipAddress`；通过 `ConnectivityManager` 的 Wi-Fi `Network`、`LinkProperties` 和路由表选择局域网接口。
- 发现 UDP、设备注册、HTTP 与文件上传 Socket 优先绑定到匹配对端地址的 Wi-Fi Network；覆盖已连接的手机热点与普通 Wi-Fi。
- 文件快传没有调用系统热点开启 API；不会为传输主动创建热点。若路由器开启 AP/client isolation、设备不在可互通子网或系统禁止本地网络访问，仍无法建立直连。

### 2.3 吞吐与多设备
- 发送端 256 KiB 分块、1 MiB BufferedOutputStream；接收端 256 KiB 拷贝缓冲，Socket 缓冲区请求调整为 2 MiB；SHA-256 预校验仍保留。
- 新增每台设备独立会话的多设备并发发送；失败按设备隔离，单个 PIN 失败不再把所有目标视作同一会话。
- 完成结果记录估算 MiB/s，便于后续真机对比。**本轮没有真实设备测速，不能声称已达到 90 MiB/s**；无线频段/信道、Wi-Fi 代际、路由器转发、存储速度和 Android 网络策略都会影响结果。

### 2.4 APK 与文本消息
- 新增 PIN 保护的远端启动器应用列表 API 和 APK 下载 API；读取 base APK 与 split APK，下载到 `Download/QingfengShare/Apps`。
- Manifest 只声明 `MAIN + LAUNCHER` 查询意图，不使用受限制的 `QUERY_ALL_PACKAGES`。无启动器入口、系统隐藏或包可见性不可见的应用不会列出；不访问应用私有数据。Split APK 以多个文件下载，尚未集成系统 PackageInstaller 的多包会话安装。
- 新增 4096 字符上限的局域网文本消息，使用同一 PIN 鉴权；消息暂存于当前页面内存，不做跨设备云同步。
- PIN 改为通过 `X-QF-Pin` 请求头传递，避免新 API 将 PIN 放在 URL 查询串中。

## 3. 安全与隐私边界

- LAN 服务继续使用 HTTP 明文。PIN、来源 IP 绑定、会话 token 与 SHA-256 分别承担鉴权/会话控制/完整性校验，不构成传输加密。
- 只建议在可信家庭/个人局域网使用；不要在公共 Wi-Fi、访客网络传输敏感文件。
- APK 访问限于 PackageManager 返回的可见启动器应用，不能读取对方应用私有数据、登录态或内部数据库。

## 4. 回归与质量结果

- Round87 文件快传专项：**22/22** 静态源代码断言。
- Round87 音乐队列专项：**8/8** 静态源代码断言。
- 历史测试脚本批次：50 个既有 `test_*.py` 脚本通过；本轮新增的文件快传专项脚本也通过。随后对文件传输/播放器代码做了小幅最终调整，并重新执行了专项脚本、播放/天气/闹钟回归。
- 播放/天气/闹钟回归：**31/31**。
- 安全源代码回归：**17/17**。
- 离线质量门禁：XML **151/151**；Kotlin 源文件 **389**；导航目的地 **78**、重复 **0**；资源引用 **157**、未解析 **0**；错误 **0**、警告 **0**。
- 对新增 Kotlin 文件做了无依赖语法扫描，没有发现 Kotlin 语法诊断；由于缺少 Android/Compose/coroutines classpath，这不等价于 Kotlin 类型检查或 Android 编译。

## 5. 未完成验证

- `./gradlew :app:compileDebugKotlin --no-daemon` 在下载原有 Gradle 8.11.1 腾讯镜像时失败：`UnknownHostException: mirrors.cloud.tencent.com`。未修改用户既有镜像源。
- 当前容器未配置 Android SDK；APK 构建、安装、真机网络互通、热点复用、时间戳恢复、APK 下载/安装和 90 MiB/s 速度基准均未执行。
- 同一 Wi-Fi 速度仍可能被 AP 隔离、路由器转发、设备 Wi-Fi 芯片/频段和闪存写入速度限制。

## 6. 变更文件

- `app/src/main/java/com/toolbox/allinone/filetools/LanShareService.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/FileShareScreen.kt`
- `app/src/main/AndroidManifest.xml`
- `app/src/main/java/com/toolbox/allinone/media/MediaPlayerScreen.kt`
- `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt`
- `SECURITY.md`、`README.md`、`reports/MASTER_VALIDATION_INDEX.md`
- `tools/test_round87_file_transfer.py`、`tools/test_round87_music_player_queue.py`、`tools/test_playback_weather_alarm_regression.py`
