# R117：每平台首选源（矩阵结论喂给播放调度）

> 版本号仍 **2.6 / versionCode 26**，工具中心仍 125 项，无新增依赖 / 权限 / Service / 资产。

## 一、动机：同平台的几个脚本，在调度里是「同一个人」

R116 的矩阵能告出「QQ 上星澜 5.3s、墨澜 1.2s」。但播放侧并不看这个结论——

`MusicPlaybackResolver` 把 JS 候选交给 `MusicSourceScheduler.plan` 时，候选的 source 是复合串：

```
"QQ · 星澜聚合音源 · JS"
```

`platformLabel()` 会把它解析成 `"QQ"`，于是**平台健康度、熔断冷却、得分全部按平台算**。
同一平台的两个脚本拿到完全相同的 `score`/`coolingDown`，排序链最后只剩一位：

```kotlin
.thenBy { it.index }   // 到达顺序
```

结果就是「谁先回谁赢」。矩阵刚测出墨澜比星澜快 4 倍，播放时一点用没有。

## 二、实现

### 1. 先把「取链耗时」单独量出来

`SelfCheckOutcome` 新增 `resolveMs`（默认 0，既有构造调用不受影响）：

- `elapsedMs` 是整次探测（含搜索）；
- `resolveMs` 只算 `musicUrl` 那一段。

用整次耗时排序会被「搜索快慢」污染——搜索走的是原生接口，跟脚本好坏无关。

### 2. 逐平台取首选

```kotlin
fun picks(outcomes): List<PlatformPick>
```

- 只看「声明了该平台且取链成功」的行；
- 按 `resolveMs` 升序（为 0 时退回 `elapsedMs`），同分保持原顺序（`minWithOrNull` + 稳定比较器）；
- 输出既含首选，也含 `1/1 可用` 这样的分数，便于判断「首选是否独苗」。

### 3. 存成偏好：只存第一名

`media/MusicSourcePreference.kt`（新文件）：

| 成员 | 作用 |
| --- | --- |
| `record(context, picks)` | 写 `pref_<平台> = 脚本名`；该平台「无可用源」时**移除旧键** |
| `best(context, 平台)` | 读首选脚本名 |
| `rankOf(context, sourceLabel, scriptName)` | 排序键：0 = 首选，1 = 其它（原生候选恒 1） |
| `scriptNameOf(source)` | `"QQ · 星澜聚合音源 · JS"` → `"星澜聚合音源"`；原生候选返回 null |
| `summary(context)` | 面板一行：「首选源：QQ 墨澜 · …」 |
| `clear(context)` | 清空，回到到达顺序 |

只存第一名、不存完整排序：矩阵只跑了一首样例曲，「第一名」比「第三名」可信得多，存全序会把噪声当结论。

### 4. 接到调度排序链上（唯一改播放路径的地方）

```kotlin
val scriptRank = MusicSourcePreference.rankOf(context, rawSource, MusicSourcePreference.scriptNameOf(rawSource))
...
.sortedWith(
    compareByDescending { it.decision.preferred }
        .thenByDescending { it.decision.remembered }
        .thenBy { it.decision.coolingDown }
        .thenBy { it.decision.score }        // 平台健康度
        .thenBy { it.decision.scriptRank }   // ← R117 新增
        .thenBy { it.index }                 // 原到达顺序
)
```

两个刻意的位置选择：

1. **排在健康度与冷却之后**：首选脚本正在熔断冷却时，不能被硬拉到最前白烧一轮探测；
2. **只在同平台内生效**：跨平台候选的 `score` 不同，前面那位已经分出胜负，`scriptRank` 不会把「QQ 的首选」压到「酷狗的健康源」前面。

`trace` 里追加 `/脚本名(pref)`，事后能核对「这次为什么先试它」。

### 5. 面板

- 矩阵跑完自动 `picks` → `record` → 刷新摘要；
- 结果区每平台一行「首选 · QQ → 墨澜聚合音源（1.2s，2/2 可用）」；
- 面板常驻一行「首选源：… · 播放时同平台内优先用它取链」（不展开矩阵也看得到）；
- 「清空首选」→ `clear` + 提示「播放时回到同平台按到达顺序」。

## 三、验证（无编译条件下）

- 静态测试 `tools/test_round347_platform_pick.py`：接口、排序键位置（必须 `score` 之后、`index` 之前）、
  `scriptNameOf` 不把平台名当脚本名、`record` 清理无可用源、面板接线；
- **用 Python 复刻 `picks` 与排序逻辑**跑样例：星澜 QQ 5320ms / 墨澜 QQ 1180ms →
  选 **墨澜**（证明按取链耗时而非到达顺序）；酷狗、网易云无成功 → 「无可用源」；
- 回归 R109–R116 全 PASS。

## 四、边界与风险

1. **未编译、未真机**：这是本轮唯一改到播放热路径的地方（排序链多一位）。真机要看两件事：
   `scheduler.plan` 的 trace 里 `order=` 是否出现 `(pref)`、以及首选脚本不可用时是否仍能正常回退到其它脚本。
2. **结论时效性**：来自一次矩阵（样例曲「晴天」），是「此刻这台机器上的相对快慢」，
   不是长期质量评分；上游恢复/劣化后需要重跑矩阵。当前**没有自动过期**，只在「该平台无可用源」时清键。
3. **只改次序，不改预算**：并发上限（`MusicNetworkPolicy.maxRaceCandidates`）、候选竞速数、
   8s 单源超时、220ms 收集窗口全部不动——所以即使偏好指向坏的源，也只是「先试它」，不会卡住整层。
4. **不覆盖的情况**：原生/跨源候选不参与偏好（切不出脚本名）；非 LX 链路完全不受影响。
5. 未新增依赖 / 权限 / Service / 资产；版本仍 2.6 / 26；工具中心 125 项；未运行 Gradle 编译与打包。

## 五、下一轮接口

- 想让偏好自动过期：`learned_at` 已存，加一句「超过 N 天视为无效」即可；
- 想存全序而不是首选：把 `pref_<平台>` 从「脚本名」改成「脚本名→名次」分隔串，`rankOf` 返回名次；
- 想做「播放失败时自动重跑该平台矩阵」：`probePlatform` 已是单格函数，失败计数（`MusicSourceScheduler.recordProbeFailure`）已存在，可直接接线。
