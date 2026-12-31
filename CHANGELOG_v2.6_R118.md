# R118：首选源自愈（过期 + 连续失败撤销）

> 版本号仍 **2.6 / versionCode 26**，工具中心仍 125 项，无新增依赖 / 权限 / Service / 资产。

## 一、动机：R117 的结论是「一次性快照」

R117 把「平台矩阵测出的同平台最快源」存成偏好并接进调度。但这条结论有两个默认假设，两个都不成立：

1. **假设结论永远有效**——上游脚本会改（星澜 4.0.2 → 4.1）、线路会劣化（加速源 429）；
2. **假设只学一次就够**——用户不会每天去点「平台矩阵」，面板上也不会提醒他结论已旧。

结果就是：某平台的首选脚本坏了，之后**每一首歌**都会先试这个坏源，白烧一轮 8s 探测预算，
而用户完全不知道为什么变慢了。

## 二、两条自愈路径

### 1. 过期：满 7 天当作没学

```kotlin
private const val MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000

fun best(context, platformLabel): String? = rawBest(...).takeIf { !isStale(context) }
fun rawBest(...)  // 不看时效：面板要区分「没学过」和「学过但过期了」
fun isStale(...)  // learned_at > 7 天
```

`rankOf` 走 `best()`，所以超期后排序自动回到到达顺序，不需要用户操作。
`summary()` 改用 `rawBest()` 并追加「（已过期）」，否则面板会静默消失，用户以为从没学过。

### 2. 连续失败：2 次撤销该平台偏好

```kotlin
const val FAILURE_THRESHOLD = 2

fun noteFailure(context, sourceLabel, reason): Boolean   // 返回「本次刚撤销」
fun noteSuccess(context, sourceLabel)                    // 一次成功即清零
fun expiredNotes(context): List<String>                  // 撤销原因，供面板红字
```

四个刻意的限定：

- **只给「该平台首选」记账**。否则每个脚本都要记一本账，存储与语义都失控（`if (current != script) return false`）；
- **一次成功即清零**。只有「连续」失败才作数，偶发抽风不误杀；
- **撤销 ≠ 剔除**。只删偏好键，候选一个不删——坏源仍会被试到，只是不再排最前（调度层本就不负责过滤）；
- **与平台健康度解耦**。`MusicSourceHealthManager` 仍按平台记熔断冷却；脚本级撤销只影响同平台次序。

### 3. 接在调度器上（两行）

```kotlin
fun recordProbeSuccess(...) { ...; MusicSourcePreference.noteSuccess(context, source) }
fun recordProbeFailure(...) {
    ...; val prefRevoked = MusicSourcePreference.noteFailure(context, source, reason)
    if (prefRevoked) MusicLog.trace(traceId, "scheduler.preference", "revoked", ...)
}
```

调用点传的是候选的复合 source（`"QQ · 星澜聚合音源 · JS"`），`scriptNameOf` 能切出脚本名；
`LxRuntime` 里传的是纯 `sourceId`，切不出脚本名 → 直接跳过，不误记。

### 4. 面板：撤销要可解释

```
首选已失效 · QQ → 星澜聚合音源（连续 2 次失败 · lx_music_url_empty）· 跑一次平台矩阵可重新学习
```

红字，且在「首选源：…」常驻行下方。用户至少知道「为什么又不按首选走了」。

## 三、验证（无编译条件下）

- 静态测试 `tools/test_round348_preference_selfheal.py`：过期判定、阈值、只记首选、成功清零、
  撤销不删候选、trace 存在、面板红字、文档口径；
- **Python 复刻状态机**跑三条用例：非首选失败不记账 / 首选连续两次失败被撤销 / 中间成功一次则不清算；
- R109–R117 九轮回归全 PASS。

## 四、边界与风险

1. **未编译、未真机**：`recordProbeFailure` 在探测热路径上多一次 `SharedPreferences` 读+写（`apply()` 异步）。
   真机需确认：失败密集时不掉帧、`scheduler.preference/revoked` 只在真撤销时出现。
2. **面板提示不实时**：`expiredNotes` 在 composable 求值，播放中撤销要**下次打开面板**才可见。
   想要实时可加一个 `mutableStateOf` + 监听（本轮未做）。
3. **7 天是拍的**：没有数据支撑这个具体数值，取「一周」是因为它既比一次会话长得多、又不至于让上游大改后还留着旧结论。
4. **撤销后不会自动重学**：只回到到达顺序。要重学仍需手动跑矩阵（下一步可接「撤销后自动跑单平台矩阵」）。
5. 未新增依赖 / 权限 / Service / 资产；版本仍 2.6 / 26；工具中心 125 项；未运行 Gradle。

## 五、下一轮接口

- **撤销后自动重学**：`noteFailure` 返回 true 处已有 trace 与平台名，接 `MusicSourceSelfCheck.probePlatform` 单格即可；
- **实时失效提示**：把 `expiredNotes` 提成 `remember { mutableStateOf(...) }` + 播放侧回调；
- **按失败率而非次数**：`miss_` 目前只存连续次数，要存「尝试/失败」两个计数才能算比率。
