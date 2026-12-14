# 清风工具箱 v2.0 音乐模块 Round8 审计

日期：2026-10-04

## 本轮目标

围绕“JS 音源问题链 + 在线直链稳定性 + 导航胶囊外框”继续做设计级整改，而不是只修单个按钮。

## 已修复

### 1. LX 搜索结果的平台来源持久化
此前 `LxSearchItem.platform` 只存在内存缓存；应用重启后恢复 `lx_item_*` 时平台为空，`LxRuntime` 无法知道歌曲来自 kg/tx/kw/wy，可能退回脚本首个 source，造成跨平台错链。

现在持久化并恢复 `platform`。

### 2. 禁止平台错配取链
带有明确平台标记的歌曲，如果当前 LX 脚本没有对应 source，不再强行使用第一个/default source。

行为变为：
- 有匹配 source：按歌曲实际平台取链。
- 单源脚本：允许使用唯一 source。
- 多源脚本但没有匹配 source：直接失败并记录原因，让上层走原生/其它回退。

这样避免“QQ 搜索结果 + 酷狗脚本 source”这类隐蔽错误。

### 3. 修复 LX 异步取链竞态
此前流程是：
`触发 JS Promise -> 再创建 CompletableFuture -> 放入 asyncResultMap`

QuickJS 在某些同步/微任务执行路径下可能先发出 `async_result`，Java 尚未注册 Future，结果被丢弃，最终表现为偶发 10 秒超时。

现在改为：
`创建 Future -> 注册 asyncResultMap -> 再触发 JS`

并保留微任务 pump 与 engine context 校验。

### 4. LX 模式真实遵循所选音质
此前 `MusicApiClient.songUrlAny(songId, br)` 进入 LX 模式后始终固定传 `320k`，因此下载 128k/无损、播放器切换音质在 LX 下都可能无效。

现在按 br 映射：
- >= 900000 -> flac
- >= 320000 -> 320k
- >= 192000 -> 192k
- 其它 -> 128k

### 5. 在线直链过期自动重取
播放地址因签名、防盗链或 CDN 过期导致 Media3 报错时：
- 仅对已有 songId 映射的 http/https 在线地址处理。
- 自动重新取一次播放地址。
- 保存新 URL -> 替换当前 MediaItem -> 保留当前播放进度并恢复播放。
- 本地文件不会进入这个循环。

### 6. 全局底部胶囊导航外框
移除 `MainScreen` 外层 CapsuleNavigationBar 的 BorderStroke，以及 `LiquidCapsuleNav` 外轮廓和选中项硬描边，避免出现“胶囊外还有一个框/白边、视觉上挡住内容”的效果。

仍保留：
- 胶囊阴影
- 半透明背景
- 选中态填充
- 自适应底部系统栏避让

## 继续观察的问题

1. `setTimeout/clearTimeout` 当前仍使用 Android Handler，`clearTimeout` 没有真实取消句柄。多数脚本不受影响，但部分高频重试脚本可能留下无效定时器。
2. 非 LX 回退中的“同名搜索”仍存在同名歌曲误匹配风险，后续应增加标题/歌手/时长综合评分，而不是直接取第一条。
3. 音源返回 URL 当前主要做 HTTP scheme 校验，尚未在取链阶段做统一的媒体类型/Range 预检；这是下一轮最值得做的稳定性增强，但不应对每次取链无条件增加额外网络请求。

## 验证

### Kotlin 语法级检查
对本轮修改的：
- `MusicApiClient.kt`
- `LxRuntime.kt`
- `LxJsEngine.kt`
- `MediaPlayerScreen.kt`
- `MainScreen.kt`
- `LiquidCapsuleNav.kt`

使用本地 Kotlin 1.9 编译器做单文件语法/明显类型错误筛查；本轮没有发现 `expecting`、`unexpected tokens`、`unclosed` 或本轮新增的明显 type mismatch。

### Gradle
尝试执行：
`:app:compileDebugKotlin --no-daemon --stacktrace`

未能开始正式 Kotlin 编译。工程原有 Wrapper 指向：
`https://mirrors.cloud.tencent.com/gradle/gradle-8.11.1-all.zip`

当前执行环境无法解析该域名（`UnknownHostException`）。按照项目要求，本轮没有修改用户原有镜像配置，也没有把静态检查结果冒充为完整 Gradle 编译通过。
