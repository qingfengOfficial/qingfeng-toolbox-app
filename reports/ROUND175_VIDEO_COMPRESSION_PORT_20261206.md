# Round175：Voyage 视频压缩链路移植

日期：2026-12-06  
版本：2.8.3 / versionCode 46（源码包，未出 APK）  
参照：`voyage-release-1.0.17-alpha.01-arm64-v8a.apk`  
状态：引擎、压缩设置界面、计划摘要、体积对比已完成；`./gradlew :app:compileDebugKotlin` 全工程编译通过；未出 APK、未真机验收

## 1. 这轮移植了什么

不是把 Voyage 的界面抄一遍，而是把它“源视频探测 → 编码器探测 → 压缩计划 → FFmpeg 参数 → 两遍执行 → 进度/体积反馈”的压缩链路落到清风现有的本地视频模块里。

保留清风原有边界：只处理用户通过 SAF 选择的本地视频，不解析网址、不下载、不上传、不内置片源。

## 2. 引擎变化

文件：`app/src/main/java/com/toolbox/allinone/media/videotools/VideoToolkitEngine.kt`

### 2.1 源视频探测

`prepare()` 现在同时使用 `MediaMetadataRetriever` 和 `MediaExtractor`：

- 宽、高、时长、旋转、总码率、是否有音轨；
- 视频帧率（`MediaFormat.KEY_FRAME_RATE`，读不到回退 30fps）；
- 视频 MIME、音频 MIME、音频码率；
- 音频 MIME 归一化为 `aac / mp3 / ac3 / eac3 / alac / opus / vorbis`，供“原声复制”判断。

### 2.2 编码器探测

首次压缩时执行一次：

```bash
ffmpeg -hide_banner -encoders
```

缓存当前构建可用的编码器，按候选顺序选：

| 编码器族 | 候选顺序 | 容器 |
|---|---|---|
| H.264 | `libx264 → libopenh264 → h264_mediacodec → mpeg4` | mp4 |
| H.265 | `libx265 → libkvazaar → hevc_mediacodec` | mp4 |
| VP9 | `libvpx-vp9` | webm |

H.265 没有可用编码器时直接报错，不会静默降级成 H.264；H.264 最后保留 `mpeg4` 兼容兜底。

### 2.3 压缩计划

新增 `CompressSettings` / `CompressPlan`，计划包含：

- 实际编码器；
- 目标宽高（按短边，宽高取偶数，`lanczos`）；
- 目标帧率（原始 / 60 / 30 / 24 / 15）；
- 码率模式：质量 / 码率 / 目标大小；
- `quality → CRF`；
- 视频码率；
- 是否两遍编码；
- 音频编码器 / 码率 / 是否复制；
- 编码速度；
- 起止时间；
- 预计输出字节数。

预设四档：

| 预设 | quality | 分辨率 |
|---|---:|---|
| 轻度 | 78 | 原始 |
| 标准 | 60 | 1080P（短边） |
| 强力 | 42 | 720P（短边） |
| 极限 | 25 | 480P（短边） |

### 2.4 quality → CRF

| 编码器 | CRF 区间 | 78 | 60 | 42 | 25 |
|---|---|---:|---:|---:|---:|
| libx264 | 16–34 | 20 | 23 | 26 | 30 |
| libx265 | 18–36 | 22 | 25 | 28 | 32 |
| libvpx-vp9 | 22–46 | 27 | 32 | 36 | 40 |

公式：

```
crf = round(maxCrf - (quality / 100) * (maxCrf - minCrf))
```

### 2.5 码率模式

- **质量**：软件编码器走 CRF；硬件/`mpeg4` 没有 CRF，按 `宽 × 高 × fps × 质量系数 × 编码效率 / 1000` 估算码率。
- **码率**：直接使用用户设置的 `videoBitrateKbps`，限制 200–40000。
- **大小**：按目标 MB 反算：

```
totalKbps = targetSizeMb * 1048576 * 8 / 1.02 / 1000
videoKbps = (totalKbps - audioKbps * durationSec) / durationSec
```

只有“目标大小 + libx264/libx265/libvpx-vp9”才启用两遍编码。

### 2.6 音频策略

- 没有音轨或选择“静音”：`-an`。
- “原声”且源音频编码与容器兼容：`-map 0:a:0? -c:a copy`。
  - H.264/H.265：`aac / mp3 / ac3 / eac3 / alac / mp2`
  - VP9：`opus / vorbis`
- 其他情况重新编码：
  - H.264/H.265：`aac → libfdk_aac`
  - VP9：`libopus → opus → libvorbis → vorbis`

### 2.7 FFmpeg 参数

固定顺序：

```
-nostdin -hide_banner -y
[-ss 起始秒]
-i 输入
-t 时长
-map 0:v:0
-vf "scale=W:H:flags=lanczos,fps=F,setsar=1,format=yuv420p"
-c:v 编码器
[编码器参数]
-g fps*2
[两遍参数]
[音频参数 或 -an]
-map_metadata 0
[mp4: -movflags +faststart]
输出
```

编码器参数：

- `libx264/libx265`：`-preset veryfast|medium|slow`，质量模式 `-crf N`，否则 `-b:v Nk`；x265 额外 `-x265-params log-level=error`。
- `libvpx-vp9`：`-row-mt 1 -deadline good -cpu-used 5|3|1`，质量模式 `-crf N -b:v 0`，否则 `-b:v Nk`。
- `libkvazaar`：`-kvazaar-params preset=superfast|medium|slow`，`-b:v Nk`。
- 其他编码器：`-b:v Nk`。

### 2.8 两遍与进度

- 第一遍：`-pass 1 -passlogfile <prefix> -an -f null /dev/null`。
- 第二遍：`-pass 2 -passlogfile <prefix>`，写正式输出。
- passlog 目录：`cacheDir/video_toolkit/pass_<uuid>/stats`，结束后递归删除。
- 进度：单遍/第二遍用“输出文件字节 / 预计字节”和 FFmpeg 时间取较大值；第一遍用时间；两遍合并为 `(遍序号 + 当前遍进度) / 总遍数`。
- 输出按 UUID 命名，保存时使用 `QfVideo_compress_<codec>_<timestamp>.<ext>`。

### 2.9 空间预检

压缩前检查缓存分区可用空间：

```
required = max(预计输出 * 2, 64MB)
```

不足时直接提示，不启动 FFmpeg。

## 3. 界面变化

文件：`app/src/main/java/com/toolbox/allinone/media/videotools/VideoToolkitScreen.kt`

- 预设 chips：轻度 / 标准 / 强力 / 极限。
- “计划摘要”卡片：
  - 编码器族、实际宽高、fps；
  - 实际编码器、单遍/两遍、预计大小；
  - 质量/CRF 或码率；
  - 音频复制 / 音频编码 / 无音频。
- “高级设置”折叠面板：
  - 编码器：H.264 / H.265 / VP9；
  - 分辨率：原始 / 4K / 2K / 1080P / 720P / 480P / 360P；
  - 帧率：原始 / 60 / 30 / 24 / 15；
  - 码率模式：质量 / 码率 / 大小；
  - 质量滑杆 0–100；
  - 码率滑杆 200–12000 kbps；
  - 目标大小滑杆 5–200 MB；
  - 音频：原声 / 压缩 / 静音；
  - 音频码率：64 / 96 / 128 / 192 / 256 kbps；
  - 编码速度：快 / 均衡 / 慢。
- 完成卡片显示“原大小 → 输出大小 · 缩小/增大百分比”。
- 其他操作（裁剪、变速、抽帧、静音、旋转、GIF）保持原有链路，不受压缩改动影响。

## 4. 顺带修复的编译阻塞

全工程 `:app:compileDebugKotlin` 暴露出上一轮音乐模块遗留的 6 个编译错误：`MusicApiClient` 调用了 `NcmDirectClient` 中不存在的 `toplistListGet()`、`topArtistListGet()`、`playlistDetailGet()`。

本轮在 `NcmDirectClient.kt` 补上这三个直连接口：

- `/api/toplist` → `List<NcmToplistInfo>`；
- `/api/toplist/artist` → 原始 `JSONObject`，由 `MusicApiClient` 解析；
- `/api/v6/playlist/detail`（失败回退 `/api/playlist/detail`）→ `List<OnlineSong>`。

这不是视频功能的一部分，但不补的话整个工程无法编译，源码包交付后用户也构建不了。

## 5. 验证

已做：

```bash
cd src
JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2 \
./gradlew :app:compileDebugKotlin --offline --console=plain \
  -Dorg.gradle.jvmargs="-Xmx2560m -XX:MaxMetaspaceSize=512m -Dfile.encoding=UTF-8"
```

结果：`BUILD SUCCESSFUL`，全工程 Kotlin/Compose 编译通过。仅有工程既有的弃用/可空性警告，没有错误。

未做：

- 未运行 `assembleDebug/assembleRelease`，未生成 APK。
- 未在真机跑 FFmpeg，未验证各品牌对 `libx264/libx265/libvpx-vp9`、10bit/HDR、可变帧率、超长视频的兼容性。
- 两遍编码只对目标大小模式启用，大文件耗时和发热仍需真机验证。
- 未做批量队列、字幕烧录、水印、音频提取。

## 6. 关键文件

- `app/src/main/java/com/toolbox/allinone/media/videotools/VideoToolkitEngine.kt`
- `app/src/main/java/com/toolbox/allinone/media/videotools/VideoToolkitScreen.kt`
- `app/src/main/java/com/toolbox/allinone/media/NcmDirectClient.kt`
- `app/build.gradle.kts` → 2.8.3 / 46
- `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt` → 2.8.3 / 46
