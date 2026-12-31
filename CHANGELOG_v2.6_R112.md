# R112：音源自检（真取链验证，几秒看出能不能播）

> 版本号仍 **2.6 / versionCode 26**，工具中心仍 125 项，无新增依赖 / 权限 / Service。

## 一、为什么做这个

前几轮把音源从「随包内置」改成「云端清单 + 实时下载」，又补了 sha256 与加密地址识别，但**「这个源到底能不能播」仍然只能靠放一首歌碰运气**：

- 诊断页（`MusicLxController.inspect`）只做脚本握手，**故意不搜歌、不取链**，所以矩阵里各平台一律显示「待测」；
- 测速面板要求「先播放一首歌」才有样例，新装源的人根本走不到这一步。

R112 用一个固定样例曲把整条链路跑通，结果直接给结论 + 原因。

## 二、实现

### 1. 新增 `media/MusicSourceSelfCheck.kt`

| 组成 | 说明 |
| --- | --- |
| `SelfCheckOutcome` | `sourceId/name/ok/headline/detail/platformId/urlHost/elapsedMs/checkedAt`，`oneLine()` 生成卡片摘要 |
| `run(context, source, keyword)` | 握手 → 选平台 → 取真实歌曲 → 调 `musicUrl` → 判定；失败不抛异常，按原因分类返回 |
| `runAll(context, sources)` | 批量（保留给「全部自检」用） |
| `record/lastLine/log` | 结果写 `qf_self_check`（按源 id 存一行摘要）+ 写既有 LX 诊断日志环形缓冲 |

链路细节：

1. `LxRuntime.engineFor(context, source)` 拿该源引擎；`lastSources` 为空 → 「脚本没有声明音源」。
2. 平台顺序 `tx/qq → kw → kg → wy → mg`；脚本没声明某平台就跳过并记原因。
3. `LxMusicResolver.search(平台, "晴天", 5)` 拿**真实歌曲 id**（不是硬编码 songmid，避免上游改 id 就永远失败）。
4. `LxMusicResolver.resolveUrl(engine, 平台, item, LxQualityPolicy.select("128k", meta.qualitys))`。
5. 成功：`ok=true`，headline = 「QQ 取链成功 1234ms」，detail = 曲目 / 音质 / 域名。
6. 失败：读 `engine.lastActionOutcome(平台, "musicUrl")` 翻成中文原因（见下）。

### 2. `LxJsEngine` 记录动作结局

新增 `lastOutcomes`（`sourceId|action` → `outcome`），在 `invokeSourceActionLocked` 写 trace 处同步写入；对外 `fun lastActionOutcome(sourceId, action = "musicUrl"): String?`。

这样自检能区分：`encrypted_unsupported`（加密地址）/ `timeout` / `empty` / `invalid_result` / 其它（后端失效或无版权）。

### 3. UI（`MusicEcosystemSheet`）

- 云端音源卡片：已安装时尾部出现「自检」按钮（进行中显示转圈，与安装共用 `CircularProgressIndicator` 位）。
- 点击后 `importResult` 先显示「正在自检…」，完成后显示一行结论；同时 `MusicSourceSelfCheck.record(...)` 持久化。
- 卡片状态行下方新增「上次自检：…」，打开面板时按当前源列表懒加载（`LaunchedEffect(lxSources)`）。

## 三、隐私与边界

- 只读公网搜索 + 脚本自身的取链接口；**不注入 Cookie、不带会员凭据、不上传任何信息**；不采集用户歌单。
- 样例曲是写死的「晴天」+ 128k：只验证「源能不能取到可播地址」，不代表每个平台/每首歌都能播。
- 结果为真机网络下的即时状态，上游后端随时可能变；卡片显示的是**上次自检**，不是"永久可用"。
- 「全部自检」逻辑（`runAll`）已备好，UI 暂只做单源自检，避免一次点出 3 个源 × 5 个平台的连环请求。

## 四、验证

| 检查 | 结果 |
| --- | --- |
| `tools/test_round342_music_selfcheck.py` | PASS |
| `test_round339` / `test_round340` / `test_round341` | PASS（清单/加速层/完整性未受影响） |
| `test_round325`–`337` 回归 | PASS |
| `lh validate` | 通过（145 节点 / 239 边） |
| 长任务门禁 `--can-stop` | `can_stop=YES` |
| `校验索引.py` | 通过 |

未运行 Gradle、未装机、未真机点「自检」——自检按钮的实际表现、样例搜索是否被墙、加密判定文案都要真机再确认。
