# Round165 音乐体检与信息卡

日期：2026-12-06  
版本：2.7.1 / versionCode 39  
基线：2.7.0 / Round164 音乐接口升级  
状态：源码与静态检查完成，**未运行 Gradle、未实机验证**。

## 1. 本轮目标

用户要求继续增强音乐模块，重点为功能补强、歌曲信息展示、音源诊断，并继续移植参考播放器能力。本轮不推翻现有深色玻璃 + 暖金色视觉，只在现有页面内补信息与诊断入口。

## 2. 新增：主动音源体检

新增 `app/src/main/java/com/toolbox/allinone/media/MusicApiDiagnostics.kt`。

与 `MusicDiagnostics` 的只读快照不同，`MusicApiDiagnostics.run()` 会主动发起轻量请求：

| 组 | 检查项 | 判定方式 |
|---|---|---|
| 接口 | 默认代理 `/cloudsearch` | 请求返回 `result.songs`，记录条数与主机 |
| 接口 | 网易云直连 `/cloudsearch` | 直连返回条数；0 条视为可能限流 |
| 平台 | QQ 搜索 | `LxMusicResolver.searchByPlatform("qq")` 返回条数 |
| 平台 | 酷狗搜索 | `searchByPlatform("kugou")` 返回条数 |
| 平台 | 酷我搜索 | `searchByPlatform("kuwo")` 返回条数 |
| 播放 | 当前播放地址 | `MusicUrlProbe.probeWithLengthDetailed()`，Range 读 1 KiB |
| 脚本 | LX 音源 | `LxRuntime.isLxActive` + `MusicSourceStore.activeSources` 数量 |

约束：

- 每项 12 秒超时；并发执行，避免一个端点卡死拖住整页。
- 只展示主机、状态码、延迟、返回条数；不展示完整签名 URL。
- 结果为 `OK / FAIL / SKIP` 三态；未在播放在线音频时当前地址为 `SKIP`，不算失败。

`MusicMineScreen` 的诊断弹窗新增「接口与音源体检」区块，按钮为「开始检测 / 重新检测」，结果逐行显示。

## 3. 歌曲信息卡补强

修改 `MediaPlayerScreen.kt` 的 `TrackInfoSheet`：

- 新增「接口模式」：网易云直连 / 代理 + 当前真正成功的代理主机（`MusicApiClient.activeBase()`）。
- 新增「缓冲进度」：已缓冲时长 + 百分比。
- 新增「剩余时长」：总时长减当前位置，避免用户自己算。
- 新增「下一首」：读取队列 `queueIndex + 1`；队列末尾明确显示「队列末尾」，单曲显示「单曲播放」。
- 新增「音源健康」：读取 `MusicSourceHealthManager.load(context, source)`，显示成功/失败次数与平均延迟；无样本显示「暂无样本」。
- 原有播放状态、实际音源、实际音质、播放进度、队列位置、媒体格式、来源主机保留。

## 4. 移植：手动绑定本地歌词

参考 MeloX 的 local lyric binding 思路，新增 `MusicLyricBinding.kt`：

- 以音频 Uri 为 key，把用户选择的 `.lrc` Uri 存入 `music_lyric_binding` SharedPreferences。
- 歌词页通过 `ActivityResultContracts.OpenDocument()` 选择歌词文件，并调用 `takePersistableUriPermission` 持久授权。
- `loadLrc()` 的读取顺序改为：手动绑定 → 同名 `.lrc`。
- 手动绑定文件读取失败或为空时，自动回退同名 `.lrc`，不会因为一次错选把歌词彻底卡死。
- 歌词页空状态新增「绑定本地歌词 / 更换歌词文件 / 解除绑定」，并显示已绑定文件名。
- 「更多」面板新增「恢复自动歌词」：解除手动绑定并重走同名/在线歌词，避免绑定错文件后无法回退。

这是对 Round79 差距表中“本地歌词绑定”项的补齐；没有复制 MeloX 源码，只按相同交互目标重写。

## 5. 改动文件

- 新增 `app/src/main/java/com/toolbox/allinone/media/MusicApiDiagnostics.kt`
- 新增 `app/src/main/java/com/toolbox/allinone/media/MusicLyricBinding.kt`
- 修改 `app/src/main/java/com/toolbox/allinone/media/MusicMineScreen.kt`
- 修改 `app/src/main/java/com/toolbox/allinone/media/MediaPlayerScreen.kt`
- 修改 `app/build.gradle.kts`（2.7.1 / 39）
- 修改 `CHANGELOG_v2.3.md`

## 6. 验证与限制

已完成：

- Kotlin 源文件括号/字符串词法平衡检查（4 个改动文件均通过）。
- 符号重复检查：`MusicApiDiagnostics`、`MusicLyricBinding`、`hostLabel` 无重复定义。
- 关键 API 签名核对：`MusicApiClient.get`、`NcmDirectClient.searchCloudGet`、`LxMusicResolver.searchByPlatform`、`MusicUrlProbe.probeWithLengthDetailed`、`MusicSourceHealthManager.load`。

未执行：

- Gradle / Kotlin 编译。
- APK 打包与真机验证。

已知风险：

- 公共代理节点仍可能限流或 503；体检会把失败原因直接显示出来，但不会自动修复上游。
- QQ/酷狗/酷我搜索 0 条可能是关键词无结果，也可能是风控；当前统一标为失败，便于发现异常，但不等于接口一定挂了。
- 手动歌词绑定依赖 SAF 提供商支持持久授权；不支持时会退化为本次会话可用，绑定失败会回退同名 `.lrc`。
- 当前工程仍受 4GB 内存限制，之前多次 `:app:compileDebugKotlin` OOM；本轮未擅自编译。
