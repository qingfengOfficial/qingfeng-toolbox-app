# Voyage 1.0.17 视频压缩链路还原

目标 APK：`voyage-release-1.0.17-alpha.01-arm64-v8a.apk`
分析入口：`classes15.dex` / `classes14.dex`
核心包：`com.chuanyi.voyage.videocompress`、`com.chuanyi.voyage.ui.videocompress`
底层：`com.chuanyi.voyage.media.ffmpeg.FfmpegKitMediaTool`

结论：Voyage 不是“选一个预设，拼一条 `-vf scale`”的简单压缩，而是：

**源视频探测 → 编码器能力探测 → 生成压缩计划（分辨率/帧率/码率/CRF/音频/两遍）→ 按计划拼 FFmpeg 命令 → 单遍或两遍执行 → 按输出字节回报进度 → 体积对比 → 保存。**

---

## 1. 总体调用链

```
VideoCompressScreen
  └─ VideoCompressViewModel
      ├─ 读取源视频：VideoSourceInfo(width,height,frameRate,duration,size,videoCodec,audioCodec,audioBitrate,bitrate)
      ├─ 读取可用编码器：FfmpegKitMediaTool.availableEncoders()
      ├─ 生成计划：gkt1.lI(source, settings, availableEncoders) -> VideoCompressPlan
      └─ 执行：VideoCompressProcessor.process(request)
          ├─ 预检 + 生成计划
          ├─ 输出到 ffmpeg/video-compress/output/<uuid>.<ext>
          ├─ 两遍编码时创建 ffmpeg/video-compress/pass/<uuid>/stats
          ├─ 单遍：VideoCompressPass.Single
          ├─ 两遍：VideoCompressPass.First -> Second
          ├─ 逐遍执行，合并总进度
          └─ 结束后清理 passlog，返回输出文件
```

关键类型：

| 类型 | 作用 |
|---|---|
| `VideoSourceInfo` | 宽、高、帧率、时长、大小、视频编码、音频编码、音频码率、总码率 |
| `VideoCompressSettings` | 编码器族、分辨率、帧率、音频模式、音频码率、码率模式、质量、视频码率、目标大小、编码速度、裁剪起止 |
| `VideoCompressPlan` | 最终宽高、帧率、CRF、视频码率、是否两遍、音频编码器/码率/是否复制、编码速度、裁剪区间 |
| `VideoCompressPass` | `Single` / `First` / `Second` |
| `VideoCompressProcessor` | 负责预检、输出命名、passlog、执行 Flow、错误提取 |

---

## 2. 预设不是直接映射到 CRF

`VideoCompressPreset` 只有三件事：

| 预设 | 标题 | quality | 分辨率 |
|---|---|---:|---|
| Light | 轻度 | 78 | Source（原始） |
| Standard | 标准 | 60 | P1080（短边 1080） |
| Strong | 强力 | 42 | P720（短边 720） |
| Extreme | 极限 | 25 | P480（短边 480） |

`quality` 不是 CRF 本身，而是一个 0–100 的“质量分”。真正 CRF 在生成计划时按编码器区间反算：

```
crf = round(maxCrf - (quality / 100) * (maxCrf - minCrf))
```

| 编码器 | CRF 区间 |
|---|---|
| libx264 | 16 – 34 |
| libx265 | 18 – 36 |
| libvpx-vp9 | 22 – 46 |

换算结果：

| quality | libx264 | libx265 | libvpx-vp9 |
|---:|---:|---:|---:|
| 78（轻度） | 20 | 22 | 27 |
| 60（标准） | 23 | 25 | 32 |
| 42（强力） | 26 | 28 | 36 |
| 25（极限） | 30 | 32 | 40 |

也就是说，Voyage 的“轻度/标准/强力/极限”同时改变 **分辨率 + CRF**，不是只改分辨率。

---

## 3. 分辨率按“短边”限制，不按宽度

`VideoResolution` 的字段是 `maxShortEdge`：

| 选项 | 短边上限 |
|---|---:|
| Source | null（不缩放） |
| 4K | 2160 |
| 2K | 1440 |
| 1080P | 1080 |
| 720P | 720 |
| 480P | 480 |
| 360P | 360 |

计算逻辑：

```
short = min(sourceWidth, sourceHeight)

if maxShortEdge == null || short <= maxShortEdge:
    targetWidth  = sourceWidth
    targetHeight = sourceHeight
else:
    scale = maxShortEdge / short
    targetWidth  = round(sourceWidth  * scale)
    targetHeight = round(sourceHeight * scale)

targetWidth  = max(targetWidth  - targetWidth  % 2, 2)
targetHeight = max(targetHeight - targetHeight % 2, 2)
```

所以竖屏 1080×1920 选 720P，会得到 720×1280，而不是把宽度压到 720 后高度变成 1280 的“碰巧正确”。横屏、竖屏、方屏都按短边统一。

---

## 4. 编码器候选与运行时选择

`VideoCodecFamily` 给每个编码器族一个候选列表，运行时从“当前 FFmpeg 构建可用编码器集合”里取第一个：

| 编码器族 | 候选顺序 | 容器 | 码率效率 |
|---|---|---|---:|
| H.264 | `libx264` → `libopenh264` → `h264_mediacodec` | mp4 | 1.00 |
| H.265 | `libx265` → `libkvazaar` → `hevc_mediacodec` | mp4 | 0.65 |
| VP9 | `libvpx-vp9` | webm | 0.72 |

注意：硬件编码器（`h264_mediacodec`、`hevc_mediacodec`）只是兜底，不保证支持 CRF。计划里只有软件编码器才走 CRF；其他编码器走 `-b:v`。

---

## 5. 音频链路

`VideoAudioMode`：`Original` 原声 / `Compress` 压缩 / `Mute` 静音。

音频计划分三种：

1. **没有音轨，或选择静音**：不加音频参数，最终命令里是 `-an`。
2. **原声 + 未裁剪 + 源音频编码与容器兼容**：直接复制音轨，`-c:a copy`。
3. **其他情况**：重新编码。

兼容集合：

| 视频编码 | 可复制的音频编码 |
|---|---|
| H.264 / H.265 | `aac`, `mp3`, `ac3`, `eac3`, `alac`, `mp2` |
| VP9 | `opus`, `vorbis` |

音频编码器候选：

| 视频编码 | 候选 |
|---|---|
| H.264 / H.265 | `aac` → `libfdk_aac` |
| VP9 | `libopus` → `opus` → `libvorbis` → `vorbis` |

如果源音频码率读不到，复制时按 128 kbps 记录；重新编码时使用设置里的音频码率（默认 128 kbps）。

---

## 6. 码率模式

`VideoRateMode` 三种：

### 6.1 质量（Quality）

按第 2 节的 CRF 公式。只有 `libx264`、`libx265`、`libvpx-vp9` 有 CRF 区间；其他编码器没有 CRF，回退到码率。

### 6.2 码率（Bitrate）

直接使用设置里的 `videoBitrateKbps`（默认 4000），最后 clamp 到 **200–40000 kbps**。

### 6.3 大小（TargetSize）

按目标文件大小反算视频码率：

```
totalKbps = (targetSizeMb * 1048576 * 8) / 1.02 / 1000
audioKbps = 音频需要重新编码 ? audioBitrateKbps : 0
videoKbps = (totalKbps - audioKbps * durationSec) / durationSec
videoKbps = clamp(videoKbps, 200, 40000)
```

`1.02` 是容器/封装开销系数。只有 `TargetSize` 且编码器属于 `{libx264, libx265, libvpx-vp9}` 时才启用两遍编码。

---

## 7. 最终 FFmpeg 命令（精确顺序）

### 7.1 命令骨架

```bash
-nostdin -hide_banner -y \
[-ss <startSec>] \
-i <source> \
-t <durationSec> \
-map 0:v:0 \
-vf "<filters>" \
<codecArgs> \
[两遍参数] \
<音频参数 或 -an> \
-map_metadata 0 \
[mp4 时 -movflags +faststart] \
<output>
```

### 7.2 视频滤镜

按需拼接，顺序固定：

```
scale=<w>:<h>:flags=lanczos   # 只有发生缩放时
fps=<fps>                     # 只有改帧率时
setsar=1
format=yuv420p
```

即使不缩放、不改帧率，也一定带 `setsar=1,format=yuv420p`。

### 7.3 编码参数

所有编码器先加：

```
-c:v <encoder>
```

然后按编码器分支：

**libx264 / libx265**

```
-preset <veryfast|medium|slow>
-crf <crf>          # 质量模式
# 或
-b:v <videoKbps>k   # 码率/大小模式

# libx265 额外：
-x265-params log-level=error
```

**libvpx-vp9**

```
-row-mt 1 -deadline good
-cpu-used <5|3|1>
-crf <crf> -b:v 0    # 质量模式
# 或
-b:v <videoKbps>k    # 码率/大小模式
```

**libkvazaar**

```
-kvazaar-params preset=<superfast|medium|slow>
-b:v <videoKbps>k
```

**其他编码器（含 MediaCodec / openh264）**

```
-b:v <videoKbps>k
```

最后所有编码器统一加：

```
-g <round(fps * 2)>
```

即关键帧间隔约 2 秒。

### 7.4 编码速度映射

| 速度 | x26x preset | kvazaar preset | VPX cpu-used |
|---|---|---|---:|
| 快 | veryfast | superfast | 5 |
| 均衡 | medium | medium | 3 |
| 慢 | slow | slow | 1 |

### 7.5 两遍编码

只有 `TargetSize` + 软件编码器时：

第一遍：

```
-pass 1 -passlogfile <prefix>
-an -f null /dev/null
```

第二遍：

```
-pass 2 -passlogfile <prefix>
<音频参数>
-map_metadata 0
[mp4: -movflags +faststart]
<output>
```

passlog 目录：`ffmpeg/video-compress/pass/<uuid>/`，文件名 `stats`，结束后删除。

### 7.6 音频参数

复制：

```
-map 0:a:0? -c:a copy
```

重新编码：

```
-map 0:a:0? -c:a <audioEncoder> -b:a <audioKbps>k
```

静音/无音轨：

```
-an
```

### 7.7 完整示例

以 H.264、1080P、质量 60（CRF 23）、均衡、原声可复制、无裁剪为例：

```bash
ffmpeg -nostdin -hide_banner -y \
  -i input.mp4 \
  -t 123.456 \
  -map 0:v:0 \
  -vf "scale=1920:1080:flags=lanczos,setsar=1,format=yuv420p" \
  -c:v libx264 -preset medium -crf 23 \
  -map 0:a:0? -c:a copy \
  -map_metadata 0 \
  -movflags +faststart \
  -g 60 \
  output.mp4
```

> 注：`-g` 在真实代码里位于视频编码参数之后、pass 参数之前；上面为了可读性放在音频后，实际拼装顺序以 7.1 为准。

---

## 8. 进度与体积对比

Voyage 的进度不是直接读 FFmpeg 的 `-progress`，而是：

1. 先估算输出总字节：

```
estimatedBytes = (videoKbps + (音频编码 ? audioKbps : 0)) * 1000 / 8 * durationSec * 1.02
```

2. 监听输出文件长度，每增长 **524288 字节（512 KB）** 发一次进度事件。
3. 单遍：`progress = outputBytes / estimatedBytes`。
4. 两遍：`progress = (passIndex + currentPassFraction) / passCount`。
5. 第一遍输出到 `/dev/null`，进度用“已处理时长/总时长”或 FFmpeg 统计；第二遍用输出文件长度。
6. 结束后读原文件与输出文件大小，做 `SizeComparison` / `ComparisonBar`。

---

## 9. 输出命名

```
name = 源文件名去掉最后一个扩展名
name = name.replace(Regex("[\\\\/:*?\"<>|]"), "_")
name = name.take(120)
if name.isBlank(): name = "Voyage 压缩视频"

output = <outputDir>/<uuid>.<codecExtension>
```

`outputDir = ffmpeg/video-compress/output`，输出先落应用私有缓存，再由 UI 让用户保存/分享。

---

## 10. 与清风当前视频压缩的差距

| 项目 | Voyage 1.0.17 | 清风 v2.8.2 Round174 |
|---|---|---|
| 视频编码 | H.264 / H.265 / VP9，运行时选可用编码器 | 固定 `mpeg4` |
| 质量 | CRF 区间 + quality 反算 | 固定 `-q:v 4` |
| 缩放 | 按短边，偶数为准，lanczos | 按宽度，偶数为准 |
| 帧率 | 原始/60/30/24/15 | 保持原始 |
| 音频 | 原声复制 / 重编码 / 静音 | 固定 `aac 128k` |
| 码率模式 | 质量 / 码率 / 目标大小 | 无 |
| 两遍编码 | 目标大小 + 软件编码器时启用 | 无 |
| 编码速度 | 快/均衡/慢 | 无 |
| 关键帧 | `-g fps*2` | 无 |
| 进度 | 按输出字节 + 两遍合并 | 按 FFmpeg 时间 |
| 体积对比 | 原文件 vs 输出 | 无 |
| 计划摘要 | 编码/分辨率/帧率/预计大小 | 无 |

---

## 11. 移植到清风的落点（不改现有 UI 也能先做的部分）

1. `VideoToolkitEngine.CompressPreset` 从 `maxWidth` 改为 `maxShortEdge`，新增 `SOURCE/4K/2K/1080/720/480/360`。
2. `buildCommand` 的 `COMPRESS` 分支改为：
   - 运行一次 `ffmpeg -hide_banner -encoders` 或在首次压缩时探测，缓存可用编码器集合；
   - 按 `libx264 → libopenh264 → h264_mediacodec` 选第一个；
   - 用 `scaledSizeByShortEdge`；
   - 用 `qualityToCrf`；
   - 音频按“可复制则复制，否则 aac，静音则 -an”；
   - 加 `setsar=1,format=yuv420p` 和 `-g fps*2`。
3. UI 的“压缩”面板增加四档预设（轻度/标准/强力/极限），先不做高级面板；这已经能覆盖 Voyage 80% 的体验。
4. 第二阶段再加：编码器族、帧率、码率模式、目标大小、两遍编码、体积对比。
5. 不建议直接照搬的部分：
   - `TargetSize` 两遍编码对手机存储和耗时要求高，必须做大文件空间预检和可取消；
   - `libx265` 在部分 arm64 设备上很慢，默认仍用 H.264；
   - `h264_mediacodec` 不支持 CRF，必须回退码率；
   - `-c:a copy` 只在源音频编码与容器兼容时使用，否则部分 MP4 会失败；
   - VP9 输出 webm，清风现有保存逻辑要按扩展名/MIME 适配。

---

## 12. 一句话总结

Voyage 的压缩链路核心是 **“短边缩放 + 编码器候选 + quality→CRF 反算 + 音频复制优先 + 目标大小两遍编码 + 输出字节进度”**。清风现在只做到了“固定 mpeg4 + 固定 q:v + 按宽度缩放”，差距主要在编码器选择、CRF、音频策略、两遍编码和计划/体积反馈，而不是界面。
