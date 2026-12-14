# Round174：本地视频处理工具箱

日期：2026-12-06  
版本：2.8.2 / versionCode 45（源码，未编译 APK）  
状态：源码已写入；引擎与页面完成 Kotlin/Compose 编译检查；路由与工具入口已静态接入；未运行 Gradle 全工程编译、未出 APK、未真机验收

## 1. 定位

这轮从 Voyage 的「视频压缩 / 变速 / 抽帧 / 截图 / 水印 / M3U8 / M4S / yt-dlp」中，只取**本地视频处理**这一组实用能力，不移植解析、下载、去水印或任何绕过平台限制的链路。

- 输入：用户通过系统文件选择器选择的本地视频。
- 处理：FFmpegKit 在应用私有缓存中完成，不上传、不请求网络。
- 输出：先写入私有缓存，再由用户通过系统文件选择器保存到自己的目录。
- 不内置片源、不提供在线解析、不下载受版权保护的视频。

## 2. 功能

入口：工具中心 → 媒体 →「视频处理」，路由 `video_toolkit`。

| 操作 | 行为 | 输出 |
|---|---|---|
| 压缩 | 按 1080p / 720p / 480p 目标宽度等比缩小，不放大原视频 | MP4 |
| 裁剪 | 用两个滑杆选择起止时间，重新编码截取片段 | MP4 |
| 变速 | 0.5x / 1.5x / 2x，视频 `setpts` 与音频 `atempo` 同步 | MP4 |
| 抽帧 | 拖动时间点导出单帧图片 | JPG |
| 静音 | 移除音轨，视频流直接复制 | MP4 |
| 旋转 | 顺时针 90° / 180° / 270° | MP4 |
| 转 GIF | 480p、10fps、循环播放 | GIF |

交互细节：

- 选择视频后显示文件名、时长、分辨率、文件大小；没有音轨时会提示。
- 处理中显示百分比进度，可取消；取消会调用 `FFmpegKit.cancel` 并清理未完成的输出。
- 处理完成后显示输出文件名、大小和「保存到文件」按钮。
- 所有输出文件先放在 `cacheDir/video_toolkit`，未导出的结果可能被系统清理。

## 3. 实现

新增：

- `app/src/main/java/com/toolbox/allinone/media/videotools/VideoToolkitEngine.kt`
  - `prepare()`：复制 SAF 输入到私有缓存，读取 `MediaMetadataRetriever` 元数据。
  - `process()`：按操作构建 FFmpeg 命令，执行并回报进度，校验返回码与输出文件。
  - 输入输出路径做引号转义；时间参数强制使用 `Locale.US` 的小数点，避免部分地区逗号小数点导致 FFmpeg 参数错误。
- `app/src/main/java/com/toolbox/allinone/media/videotools/VideoToolkitScreen.kt`
  - 文件选择、操作 chips、参数面板、进度、取消、结果保存。
  - 使用 `ActivityResultContracts.OpenDocument` 和 `CreateDocument("*/*")`，不申请存储权限。

复用：

- `dev.ffmpegkit-maintained:ffmpeg-kit-full:8.1.7`（项目已有依赖，本轮不新增库）。
- 视频编码使用 `mpeg4` + `aac`，与现有 `FileConverter` 的兼容路径一致，不启用 GPL 编码器。

修改：

- `ui/QfRoutes.kt`：新增 `VIDEO_TOOLKIT`。
- `ui/MainScreen.kt`：注册全屏路由。
- `ui/screens/ToolsScreen.kt`：新增「视频处理」入口。
- `app/build.gradle.kts`、`core/AppVersion.kt`：升级到 2.8.2 / 45。

## 4. 验证

已做：

- `VideoToolkitEngine.kt` 使用 Kotlin 2.4.21、Android 36 `android.jar`、FFmpegKit 8.1.7 classes.jar 编译通过。
- `VideoToolkitScreen.kt` 使用工程 Compose 依赖编译通过；仅剩 `ArrowBack`、`VolumeOff`、`RotateRight` 的弃用警告。
- 路由、工具入口、版本号已静态检查。
- 时间参数已改为 `Locale.US`，避免 `1,500` 这类区域格式进入 FFmpeg 命令。

未做 / 限制：

- 未运行 Gradle assemble，未生成 APK，未在真机执行 FFmpeg。
- 未验证各品牌手机对 `mpeg4` 编码、10bit/HDR、可变帧率、超长视频的兼容性。
- 「静音」使用视频流复制；如果源视频编码不适合 MP4 容器，FFmpeg 会失败，需改用重新编码。
- 处理大文件会占用与输入相近的缓存空间；本轮没有做磁盘空间预检和分片。
- 没有硬件编码、批量队列、封面水印、字幕烧录和音频提取；这些留到后续。
- FFmpegKit full 会增加 APK 体积，正式包仍需按 ABI 裁剪或按需分发。

## 5. 下一步

1. 真机跑 3 个样本：H.264 MP4、HEVC MP4、竖屏手机视频，检查压缩/裁剪/变速/GIF。
2. 为静音增加「复制失败自动重编码」回退。
3. 增加输出目录选择记忆和批量队列。
