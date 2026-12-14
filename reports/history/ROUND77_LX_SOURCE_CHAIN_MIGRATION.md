# Round77 — LX 音源脚本链路扩展移植

日期：2026-11-04  
基线：清风工具箱 v2.2 Round76  
范围：LX Music Mobile 旧版 User API 行为适配；保留清风 Compose / Media3 播放架构。

## 本轮目标与完成情况

Round77 将 Round75/76 仅覆盖 `musicUrl` 的脚本调用能力扩展到 LX User API 常用的三个动作：`musicUrl`、`lyric`、`pic`。脚本调用统一经过 QuickJS 桥接层与现有受控 HTTP transport，不引入 React Native、Redux 或 LX 播放器 UI。

| 环节 | 本轮实现 | 状态 |
|---|---|---|
| 音乐取链 | 保留 `musicUrl(song, quality)`，共用异步 action envelope，按脚本声明的音质协商 | 已接入 |
| 歌词 | 执行脚本 `lyric(song)`；映射 LRC、翻译、罗马音、逐词歌词；失败回退原生平台/网易云路径 | 已接入 |
| 封面 | 已有搜索封面优先；无缓存时执行 `pic(song)`；失败再走网易云详情接口 | 已接入 |
| 多脚本选择 | 只调用显式声明动作的脚本；按平台 ID 匹配；首个有效结果后短窗口收集并取消慢源 | 已接入 |
| 脚本请求 | 支持普通 body、urlencoded form、字符串字段 multipart formData；沿用 Round72 OkHttp transport | 部分协议兼容 |
| JS 字节/编码 | Buffer/Uint8Array 常见操作、Base64、MD5、随机字节 | 常用子集 |
| 加密 | AES-128-CBC、AES-128-ECB、RSA 公钥 NoPadding 桥接 | 常用子集 |
| 脚本导入保护 | 单脚本、ZIP 总大小、展开大小、条目数和单条目大小限制 | 已接入 |

## 关键实现

### 1. User API 动作协议

`LxJsEngine.invokeSourceAction()` 将动作、源 ID、歌曲信息及质量参数封装到统一请求结构。`musicUrl` 与 `pic` 只接受长度受限的 HTTP(S) URL；歌词以结构化 JSON 返回，并对各字段设置长度上限。歌词对象只有在包含有效正文或逐词歌词时才视作成功。

`LxRuntime.resolveActionAll()` 仅接受 `lyric` / `pic` 两个辅助动作，并要求音源显式声明对应能力。没有 `actions` 声明的旧脚本仅保留 `musicUrl` 向后兼容，不能被误判成具备歌词或封面能力。多源请求按平台标签匹配脚本，首个有效候选返回后只再收集 160ms 的快速候选，然后取消慢源。

### 2. MusicInfo 字段

`LxMusicResolver.toLxMusicInfo()` 按 LX Mobile 旧版 `MusicInfo` 形态传递 `source`、`songmid`、`hash`、`albumId`、`strMediaMid`、`albumMid`、`songId`、`rid`、`musicId`、`duration`、`coverUrl`、歌词 URL 元数据和音质元数据。

- 酷狗：`songmid` 采用 `Audioid`，`hash` 采用真实 `FileHash`；质量大小/哈希只写入上游确实返回的条目。
- QQ：保留 `songmid`、`songId`、`albumMid`、`strMediaMid` 和实际可得的质量档位数据。
- 酷我：`songmid` 采用源 `musicId`；内部 ID 不再伪装为酷狗 hash。
- `types` 为对象数组，`_types` 为按音质键组织的对象；没有数据时不虚构质量条目。

### 3. 歌词及封面调用顺序

- 歌词：已有 AMLL 网易云逐词歌词路径仍优先；存在 LX 搜索记录时再执行该平台显式声明的 `lyric` 脚本；失败后回退原生平台歌词和既有网易云接口。脚本字段映射为 `lrc / translation / roman / yrc`。
- 封面：已有 LX 搜索缓存封面优先；缓存为空时调用 `pic`；失败后再请求网易云歌曲详情。已有有效缓存不会为了再次调用脚本而增加网络请求。

### 4. QuickJS 常用兼容接口

新增/扩展 `Buffer`、`Uint8Array` 常用转换操作、`btoa/atob`、MD5、随机字节，以及 AES-128-CBC / AES-128-ECB / RSA 公钥 NoPadding。相关 Native bridge 对输入长度和算法入口做了限制；本轮没有实现完整 Node.js `Buffer` / `crypto` / WebCrypto 运行时。

### 5. 导入上限

- 单个脚本：2 MiB
- ZIP 文件：16 MiB
- ZIP 展开总量：8 MiB
- ZIP 条目：最多 64 个
- ZIP 内单个脚本：2 MiB

此前 `readBounded()` 未真正执行参数上限，本轮修复为超限即拒绝读取。

## 既有音乐功能衔接

以下能力在 Round77 基线中已经存在，本轮未重复重写：

- 音乐账号中心：多平台登录会话、Cookie 加密保存、歌单和曲目读取；部分平台依赖用户配置可信 API 桥接地址。
- 账号歌单页：播放/匹配曲目、单曲下载、勾选批量下载。
- 在线歌单页：一键下载、勾选下载、下载任务反馈。
- Round74：歌手/专辑/歌单目录结果、详情页和官方/全球榜单分组。

这些既有流程本轮通过统一 `LxSearchItem` / 播放解析能力承接；本轮没有对各平台账号网页登录流程进行真机复测，也没有宣称第三方接口当前全部可用。

## 本轮验证

- Round71：18/18
- Round72：13/13
- Round73：32/32
- Round74：27/27
- Round75：9/9
- Round76：15/15 静态检查；14/14 Kotlin 领域断言
- Round77：26/26；另有 Node bridge functional smoke 7/7
- 安全回归：17/17
- 全工程离线静态质量门禁：XML 151/151；Kotlin 383 个文件扫描；导航目的地 78 个、重复 0；资源引用 157 项、未解析 0；错误 0、警告 0

Round77 的 Node smoke 使用 Node.js stub 模拟 Native bridge 合约，能验证桥接脚本语法和数据格式，但不等同于实际 QuickJS JNI 运行。以上静态检查和脚本测试均不等同于 Android 全工程编译、APK 安装或真实平台网络播放。

## 尚未完成 / 风险

1. 当前执行环境未配置 Android SDK；本轮未完成 `assembleDebug`、`compileDebugKotlin`、APK 安装或真机播放验证。
2. `formData` 目前只支持字符串键值，不支持二进制文件/Blob multipart；没有声称覆盖所有 LX 脚本的全部 Node/浏览器接口。
3. 加密桥接只覆盖记录的算法与常见输入形式；依赖其它算法、压缩库、Node 原生模块或特殊 Buffer API 的脚本可能仍不兼容。
4. `libquickjs-android-wrapper.so` 的来源/授权证明仍是 `THIRD_PARTY_NOTICES.md` 中的发布阻塞项；本轮没有替换该 native wrapper。
5. MeloX GPL-3.0 代码与项目原有授权的组合分发问题仍需权利人处理；本轮不构成法律审查或再分发许可。
6. LX Mobile README 补充条款涉及非商业用途及 24 小时版权数据清理。本工程现有缓存、播放队列与历史记录尚未证明满足该条款；本轮不得据此宣称授权兼容已完成。

## 上游移植边界

本轮依据用户上传的 LX Music Mobile 1.9.2 源码快照审阅旧版 User API 行为，按 Kotlin/QuickJS native bridge 做兼容实现；未复制 LX 的 JS/TS 应用源码、React Native 组件、Redux store 或播放器 UI。此项为“协议/行为适配移植”，不是整个 LX Music Mobile 完整移植。
