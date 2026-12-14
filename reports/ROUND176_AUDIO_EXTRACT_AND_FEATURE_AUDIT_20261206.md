# Round176：Voyage 功能盘点 + 视频提取音频

日期：2026-12-06  
版本：2.8.4 / versionCode 47（源码包，未出 APK）  
状态：功能盘点完成；视频处理新增“提取音频”；`./gradlew :app:compileDebugKotlin` 全工程编译通过；未出 APK、未真机跑 FFmpeg

## 1. 这轮做了什么

这轮先回答“Voyage 还有哪些功能值得继续移植”，再挑其中与现有视频模块最直接的一项落地：**从本地视频提取音频**。

没有移植需要账号、破解、绕过平台限制或下载受版权保护内容的功能。

## 2. Voyage 功能盘点

Voyage 的 Manifest 组件和 dex 包名显示，它不是一个单纯工具，而是把大量小工具塞进一个 App。按模块归类：

### 2.1 清风已经覆盖，且多数更深

| 领域 | Voyage 模块 | 清风对应 |
|---|---|---|
| 计算/换算 | 计算器、单位、汇率 | 计算器、单位换算、汇率 |
| 文本 | 文字处理、二维码 | 文字工具、二维码、密码生成 |
| 文件 | 文件工具、垃圾清理、局域网传输、网盘搜索 | 文件工具、垃圾清理、局域网传输中心、网盘解析 |
| PDF/图片 | PDF 工具、Excel→PDF、拼图、实况照片 | PDF 工具箱、图片工具箱 |
| 媒体 | 在线音乐、视频播放、IPTV、短视频 | 音乐播放器、视频播放器、在线影视、视频处理 |
| 阅读 | 小说、听书、TTS | 小说阅读、换源与更新 |
| 系统 | 设备信息、网速、API 调试、验证器 | 设备信息、网速测试、网络诊断、API 调试器、TOTP |
| 生活 | 待办、倒数日、番茄钟、白噪音、日历、时钟 | 待办、倒数日、番茄钟、白噪音、日历、时钟 |
| 桌面 | 小组件 | 桌面小组件、自动化 |

### 2.2 Voyage 有、清风还缺，值得继续看

| 优先级 | 功能组 | Voyage 模块 | 判断 |
|---|---|---|---|
| 高 | 音频工具 | 视频提取音频、音频裁剪/合并/转码、人声分离、节拍器、电台 | 提取音频本轮已做；裁剪/合并/转码可继续；人声分离依赖模型或服务，先不碰 |
| 高 | 阅读增强 | 小说 TTS 朗读、听书 | 清风有阅读器，没有系统 TTS 朗读；适合下一轮 |
| 中 | 图片增强 | 长图拼接、实况照片、Excel→PDF | 长图拼接和 Excel→PDF 实用；实况照片格式兼容性复杂 |
| 中 | 生活工具 | 生理期记录、黄历、油价、食谱计时、订阅管理、单词本、木鱼 | 生理期/订阅管理/单词本更实用；黄历、油价、木鱼偏内容运营 |
| 中 | 系统工具 | 通知历史、应用搜索、通知状态栏、ADB/Fastboot、流量燃烧、速度计、假来电、动作提示 | 通知历史/应用搜索可做；ADB/Fastboot 门槛高；假来电/流量燃烧不建议 |
| 低/谨慎 | 媒体下载 | M3U8 下载、M4S 合并、yt-dlp、磁力搜索、短剧 | 涉及版权、平台条款和灰色内容，暂不移植 |
| 低/谨慎 | 账号与隐私 | 临时邮箱、临时手机号、订阅账号 | 容易被滥用，暂不移植 |
| 低 | 娱乐 | 魔方、恐龙、复古游戏 | 与工具箱定位弱相关 |

结论：下一步最顺的是 **音频工具包**（提取音频 → 裁剪 → 合并 → 转码），其次是 **阅读 TTS** 和 **长图拼接**。

## 3. 本轮落地：视频提取音频

入口不变：工具中心 → 媒体 →「视频处理」→「提取音频」。

### 3.1 支持格式

| 格式 | 编码 | 容器 | 说明 |
|---|---|---|---|
| 原样 | `-c:a copy` | 按源编码自动选 m4a/mp3/opus/ogg/flac/wav/mka | 不重新编码，最快，不能改采样率/声道/响度 |
| M4A | AAC | `.m4a` | 兼容性最好，支持码率 |
| MP3 | `libmp3lame` | `.mp3` | 通用，支持码率 |
| WAV | `pcm_s16le` | `.wav` | 无损，体积大 |
| FLAC | `flac` | `.flac` | 无损压缩 |

### 3.2 参数

- 码率：96 / 128 / 192 / 256 / 320 kbps（仅 M4A、MP3）
- 采样率：原始 / 44.1 kHz / 48 kHz
- 声道：原始 / 单声道 / 立体声
- 响度标准化：EBU R128，目标 `-16 LUFS`，`TP=-1.5`，`LRA=11`
- 原样模式自动忽略采样率、声道和响度设置，避免 `-c:a copy` 与重采样参数冲突

### 3.3 命令骨架

```bash
ffmpeg -y -hide_banner -i <input> -map 0:a:0 -vn \
  -c:a <copy|aac|libmp3lame|pcm_s16le|flac> \
  [-b:a <kbps>k] [-ar <rate>] [-ac <1|2>] \
  [-af loudnorm=I=-16:TP=-1.5:LRA=11] \
  -map_metadata 0 <output>
```

M4A 额外加 `-movflags +faststart`。

### 3.4 输出扩展名映射

原样模式下按源音频编码选择容器：

- AAC / ALAC → `.m4a`
- MP3 → `.mp3`
- Opus → `.opus`
- Vorbis → `.ogg`
- FLAC → `.flac`
- PCM → `.wav`
- AC3 / EAC3 → `.mka`
- 未知 → `.m4a`

## 4. 代码改动

- `media/videotools/VideoToolkitEngine.kt`
  - `Operation` 新增 `AUDIO`
  - 新增 `ExtractKind`、`ExtractFormat`、`ExtractSettings`
  - `Request` 新增 `extract` 参数，`outputFileName` 支持按音频编码选扩展名
  - 新增 `processExtractAudio()`、`buildExtractAudioCommand()`、`extractExtension()`
- `media/videotools/VideoToolkitScreen.kt`
  - 新增“提取音频”操作
  - 格式、码率、采样率、声道、响度标准化面板
  - 没有音轨时禁用开始按钮并提示
- `ui/screens/ToolsScreen.kt`
  - 视频处理能力标签补上“提取音频”
- `app/build.gradle.kts`、`core/AppVersion.kt`
  - 2.8.4 / 47

## 5. 验证

已做：

```bash
cd src
JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2 \
./gradlew :app:compileDebugKotlin --offline --console=plain --no-daemon \
  -Dorg.gradle.jvmargs="-Xmx2560m -XX:MaxMetaspaceSize=512m -Dfile.encoding=UTF-8"
```

结果：`BUILD SUCCESSFUL in 4m 11s`，全工程 Kotlin/Compose 编译通过，仅有既有弃用警告。

未做：

- 未出 APK，未真机跑 FFmpeg。
- 未验证 `libmp3lame`、`flac`、`pcm_s16le` 在当前 FFmpegKit full 构建中的实际可用性；`libmp3lame` 和 `flac` 通常包含，但仍需装机确认。
- 未验证不同源容器（MP4/MKV/MOV/TS）的原样复制兼容性。
- 未做人声分离、音频裁剪、合并、批量队列。

## 6. 下一步建议

1. **音频工具包**：音频裁剪、两段合并、采样率/声道/码率转换、批量提取。
2. **阅读 TTS**：调用系统 `TextToSpeech`，支持章节朗读、语速、音色、后台播放。
3. **长图拼接**：多图纵向拼接、间距/背景/圆角、超长图导出。
4. **订阅管理**：本地记录订阅周期、到期提醒、月均支出统计。

媒体下载、磁力搜索、临时邮箱/手机号、yt-dlp 这类功能涉及版权、平台条款或滥用风险，不建议继续移植。
