# Round170：设备信息移植 + 网络诊断

日期：2026-12-06  
版本：2.7.3 / versionCode 41（源码，未编译 APK）  
状态：源码已写入；设备页与网络诊断页完成本地 Compose 编译检查，网络引擎完成 JVM smoke；未运行 Gradle 全工程编译、未出 APK、未真机验收

## 1. 这轮做了什么

### 1.1 设备信息按 Voyage `DeviceProbe` / `DeviceSpec` 补全

参考 Voyage 1.0.17 的 `DeviceProbe` 与 `DeviceSpec` 字段，把设备信息从原来的十几项扩展到四组：

- **设备与系统**：品牌、制造商、型号、设备代号、产品、主板、硬件、平台、Android 版本、SDK、安全补丁、构建号、ROM、内核、运行时长。
- **芯片与图形**：SOC 厂商、SOC 型号、SOC 名称、处理器、CPU 架构、CPU 核心数、CPU 集群（按 `cpufreq/cpuinfo_max_freq` 分组，如 `4×2.00 GHz + 4×2.80 GHz`）、GPU 渲染器 / 厂商 / OpenGL 版本（EGL14 + GLES20 查询）、Vulkan 版本。
- **传感器与能力**：传感器数量、前 10 个传感器名称、相机 / NFC / 蓝牙 / 蓝牙 LE / 红外 / 指纹 / GPS / USB Host / Wi-Fi / 蜂窝 / Vulkan / OpenGL ES AEP / 低延迟音频 / 专业音频 / TV 能力。
- **屏幕与相机**：屏幕尺寸（按分辨率与 dpi 估算）、密度、分辨率、当前/支持刷新率、HDR 类型、广色域；摄像头数量与前 6 个摄像头的朝向、像素、光圈、焦距、最大视频规格。
- **存储与内存**：存储标称容量（8/16/32/64/128/256/512/1024/2048 GB 档位）、内部/外部存储总量与可用量；内存标称容量（2/3/4/6/8/12/16/18/24/32/48/64 GB 档位）、总内存/可用/占用。
- **网络、温控与电池**：网络类型、运营商、温控状态；电量、充电状态、电流、电压、温度、健康、库仑计反推容量、功率估算。

实现要点：

- `readSystemProperties()` 一次执行 `/system/bin/getprop`，避免几十次进程调用；ROM 识别覆盖 HyperOS / MIUI / HarmonyOS / MagicOS / EMUI / realme UI / ColorOS / OriginOS / One UI / Flyme。
- CPU 核心数优先读 `/sys/devices/system/cpu/possible`，失败回退 `availableProcessors()`；集群按每个核心的 `cpuinfo_max_freq` 聚合。
- GPU 通过 1×1 pbuffer 建立临时 EGL 上下文，查询 `GL_RENDERER` / `GL_VENDOR` / `GL_VERSION`，并在 `finally` 中销毁 surface/context/display。
- Vulkan 从 PackageManager 的 `android.hardware.vulkan.version` FeatureInfo 解析主/次版本。
- 相机通过 `CameraManager` + `CameraCharacteristics` 读取；`MediaRecorder` 输出尺寸推断 4K/1080P/720P。
- 不读取 IMEI、序列号、Android ID 等受权限或隐私限制的标识；不申请额外权限。
- 设备采集从 Composable 初始化的主线程移到 `Dispatchers.IO`；30 秒刷新和手动刷新都不再阻塞 UI。

### 1.2 新增网络诊断

新增独立「网络诊断」工具，不再把 TCP 80 连接测试当作 Ping：

- **Ping**：优先 `/system/bin/ping -c 1 -W 2`，解析 `time=xx ms`；部分 ROM 禁止应用执行 ping 时，自动回退 TCP 443/80 握手，并在结果中标注。
- **DNS**：`InetAddress.getAllByName()` 解析域名，显示耗时与最多 4 个 IP，地址更多时显示总数。
- **TCP 端口**：任意主机 + 1–65535 端口，3 秒连接超时，显示成功/失败与握手耗时。
- 预置百度、腾讯、淘宝、京东、B 站、Google DNS、Cloudflare、GitHub 等目标；支持自定义主机。
- 结果卡片区分成功/失败、延迟颜色分级；支持停止诊断（取消协程），完成时发系统通知。

## 2. 文件

新增：

- `app/src/main/java/com/toolbox/allinone/network/NetworkDiagnostics.kt`
- `app/src/main/java/com/toolbox/allinone/ui/screens/NetworkDiagnosticsScreen.kt`
- `reports/ROUND170_DEVICE_INFO_NETWORK_20261206.md`

修改：

- `app/src/main/java/com/toolbox/allinone/ui/screens/DeviceScreen.kt`
  - 新增 Voyage 风格字段与采集函数；主线程采集改为 IO；加载态、30 秒刷新、手动刷新容错。
- `app/src/main/java/com/toolbox/allinone/ui/QfRoutes.kt`
  - 新增 `NETWORK_DIAG = "tool_network_diag"`。
- `app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt`
  - 注册 `NetworkDiagnosticsScreen`。
- `app/src/main/java/com/toolbox/allinone/ui/screens/ToolsScreen.kt`
  - 工具中心新增「网络诊断」入口。
- `app/build.gradle.kts`
  - `versionCode 40 → 41`，`versionName 2.7.2 → 2.7.3`。
- `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt`
  - `NAME 2.3 → 2.7.3`，`CODE 5 → 41`，修掉关于页/诊断页版本不一致的旧债。

## 3. 验证

已做：

- `DeviceScreen.kt`：Kotlin 2.4.21 + Android 36 `android.jar` + 现有工程 classpath + Compose 编译器插件 2.4.21 编译通过；只有 `ArrowBack` 自动镜像、`defaultDisplay`、`supportedHdrTypes` 的弃用警告。
- `NetworkDiagnostics.kt`：Kotlin 2.4.21 独立编译通过。
- `NetworkDiagnosticsScreen.kt`：Compose 编译检查通过；只有 `ArrowBack` 与 `TabRow` 弃用警告。
- 网络引擎 JVM smoke：
  - `localhost` DNS 解析成功，返回 `127.0.0.1` 与 IPv6 回环地址。
  - `127.0.0.1:1` TCP 返回失败与“连接失败或超时”。
  - `127.0.0.1:65536` 被端口范围校验拒绝。
- 静态质量门禁：Kotlin 498 个文件，Composable destination 91 个，重复路由 0，未解析资源 0；仍有既有的 `Theme.ToolboxApp` 跨资源配置重复误报，以及质量门禁按 v2.3 任务基线给出的版本预期告警。

未做：

- 未运行 Android Gradle 全工程编译，未生成 APK。
- 未在真机验收：`getprop` 是否存在、EGL 上下文是否可用、相机字段是否需要 CAMERA 权限、不同 ROM 的 HDR/Vulkan 返回值、Ping 二进制是否可用、SAF 导出和 30 秒刷新时的滚动流畅度。
- 设备信息不读取 IMEI/序列号/Android ID；没有新增危险权限。
- 未实现 Wi-Fi 信号强度、基站信息、实时上下行吞吐测速、traceroute、HTTP 状态码探测。

## 4. 下一步

Round167 P0 的 PDF 工具箱、图片工具箱、网络诊断已全部落地。后续 P1 可按顺序评估：

1. API 调试器（请求历史、Header/Body 编辑、JSON 格式化）。
2. TOTP 验证器（本地加密密钥、二维码导入）。
3. 阅读换源与更新提醒。
4. 设备信息继续补 Wi-Fi 信号、屏幕亮度、相机物理镜头分组（需要额外权限/兼容处理）。
