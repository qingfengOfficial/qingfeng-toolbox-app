# 清风工具箱 v2.2 · Round72 音乐上游成熟实现适配

日期：2026-11-03  
基线：Round71 音乐链路与信息列表专项包  
范围：音乐模块及必要的脚本 HTTP 共享基础设施

## 1. 本轮上游身份核对

### youshen2/MeloX

- 上游地址：<https://github.com/youshen2/MeloX>
- 下载地址：<https://codeload.github.com/youshen2/MeloX/zip/refs/heads/main>
- 项目实际技术栈：Swift / SwiftUI，面向 iPhone、iPad、Mac、Apple Watch；不是 Android/Kotlin 项目。
- README 所列 Core 领域包括 Artwork、Cloud、Downloads、Library、Lyrics、Models、Networking、Playback、Settings、Updates。
- 功能目录列出 YRC 逐字歌词、翻译/罗马音、多源歌词优选、队列排序、播放恢复、批量下载、收藏与播放记录等能力。
- 主体代码声明 GPL-3.0。PV Tool 衍生歌词模板另有 Non-Commercial License；BeatNet 模型另有 CC BY 4.0。此轮不引入 PV Tool 模板或 BeatNet 模型。
- 迁移方式：只将与平台无关的模型/业务规则逐项适配成 Kotlin；不把 SwiftUI、AVFoundation、Core ML、WidgetKit、ActivityKit 文件直接放入 Android 工程。

### lyswhut/lx-music-mobile

- 上游地址：<https://github.com/lyswhut/lx-music-mobile>
- 下载地址：<https://codeload.github.com/lyswhut/lx-music-mobile/zip/refs/heads/master>
- 项目实际技术栈：React Native + Redux；package.json 显示版本 1.9.1、React Native 0.73.11、react-native-track-player 等依赖，仓库声明 Apache-2.0。
- 迁移方式：优先使用/兼容 LX 音源脚本协议；仅考虑可脱离 React Native 的纯 JS 逻辑。RN 页面、Redux store、原生 RN bridge 不直接合并到 Compose 工程。
- 第三方依赖及上游补丁仍需单独核验其许可证与版权声明，不能仅凭仓库顶层 Apache-2.0 推定所有依赖都采用同一许可证。

## 2. 下载状态与诚信边界

本执行容器无法解析 `codeload.github.com`，两条用户提供的 ZIP 地址均未成功下载；GitHub 仓库 README/目录摘要可通过网页索引核对，但 GitHub 目录文件页在当前抓取环境受限。因此本轮**没有把上游 ZIP 解压后逐文件移植**，也没有把任何上游实现冒充为已直接复制。

本轮代码改动是基于清风现有 LX JS bridge、既有 OkHttp 4.12.0 依赖，以及上游公开协议/架构说明所做的 Android 适配。要继续进行逐文件的 GPL 源码迁移，需要在对话中上传两个 ZIP（或提供可访问的本地源码目录）。

## 3. 实际代码改动

文件：`app/src/main/java/com/toolbox/allinone/media/LxJsEngine.kt`

- 以工程已有 OkHttp 4.12.0 建立独立 LX HTTP 客户端；不增加 Gradle 依赖。
- LX `request.abort()` 现在可以取消当前 OkHttp Call；修复此前 `cancel_request` 只记录日志、不能断开网络连接的问题。
- 每个 requestKey 在网络协程启动前登记，处理 JS 发起请求后立即 abort 的竞态。
- 手动跟随最多 8 次 HTTP(S) 重定向；禁止 HTTPS 降级到 HTTP。
- 跨 origin 跳转时移除 Authorization、Proxy-Authorization、Referer 和显式 Cookie；带请求体的跨 origin 重定向直接拒绝，防止表单/登录数据被转发。
- Cookie 继续按 host 隔离，并从重定向响应更新对应 host 的 cookie 状态；没有复用平台账号 Cookie。
- 限制脚本响应体最大 4 MiB，防止异常响应无界读入内存。
- 脚本引擎 reload/close 时取消在途网络 Call；保留同一运行时中既有的 host Cookie 状态，不因普通脚本重载清空登录会话。
- 不改变 QuickJS 线程模型、音源 JSON 协议、Gradle 镜像、Kotlin/Compose/Media3 版本。

## 4. 静态回归

- Round71 音乐专项：18/18 通过。
- Round72 LX HTTP transport：13/13 通过。
- Round44 音乐账号中心：21/21 通过。
- Round45 歌单批量下载：22/22 通过。
- 播放/天气/闹钟综合回归：31/31 通过。
- 合计：105 条定向静态断言通过。

本轮未执行 Gradle/Kotlin 编译、APK 打包或真机网络测试；用户此前明确表示编译由其自行进行。静态断言不等价于运行时验收。

## 5. 授权处理

- 当前尚未复制 MeloX GPL-3.0 源码，因此本轮没有擅自替换清风工具箱根目录自定义 LICENSE。
- 一旦将 MeloX 主体源码移植进组合工程，需保留原版权/许可证文件，并按 GPL-3.0 审查整个组合工程的分发要求；清风原有限制性 LICENSE 不能继续对 GPL 覆盖部分施加冲突限制。必要时需调整根目录授权声明及发行源代码提供方式。
- PV Tool Non-Commercial 内容不纳入本次计划，避免其额外限制与 GPL 冲突；BeatNet 模型暂不引入。
- LX Mobile 顶层 Apache-2.0 组件需保留 NOTICE/版权信息；其依赖仍逐个遵循自身许可证。

## 6. 下一轮直接源码移植优先级

1. MeloX `Core/Lyrics`：先对照 LRC/YRC/TTML 数据模型、多声部逐字歌词和多源歌词优选；适配清风现有 `LyricParser` 与歌词 UI，不引入 Swift UI 层。
2. MeloX `Core/Playback`：对照队列恢复、播放模式、播放记录、耳机/音频路由状态；Android 继续由 Media3 承载，不移植 AVFoundation。
3. MeloX `Core/Library` 与 `Core/Downloads`：复用可移植的数据模型/任务规则，继续接入现有 Room/下载器，避免重复存储和下载引擎。
4. LX Mobile `src`：逐个筛选不依赖 React Native 的纯 JS 音源和元数据逻辑；继续使用清风 QuickJS 宿主，不引入 RN runtime。
5. 完成许可证清单和来源映射后再删除旧实现；不在缺少上游源码证据时进行大面积替换。
