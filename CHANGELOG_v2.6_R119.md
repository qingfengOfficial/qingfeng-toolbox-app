# R119：首选失效后一键重学（单平台、面板触发）

> 版本号仍 **2.6 / versionCode 26**，工具中心仍 125 项，无新增依赖 / 权限 / Service / 资产。

## 一、动机：撤销解决了「别用坏源」，没解决「谁才好」

R118 让首选源在连续失败后自动撤销，回到到达顺序。逻辑上正确，但对用户是**信息净损失**：

```
重学前：QQ 首选 星澜（学于 4 天前）→ 失效撤销 → QQ 无偏好
```

原本至少知道「墨澜比星澜快」，撤销后连这条也没了，等于退回 R117 之前。
要补回来只有一条路：重跑测量。但**谁来触发、跑多大**是关键。

## 二、三个刻意的设计

### 1. 播放侧绝不发请求

撤销发生在 `recordProbeFailure`——播放失败的热路径上。若在那里直接跑一次「搜索 + 取链」：

- 当前这首歌正在回退，多出来的请求会挤占 8s 探测预算；
- 失败时通常是网络最差的时刻（429、DNS 抖动），重学结果必然失真；
- R116 已明确「矩阵代价 ≈ 源数 × 5，所以要单独入口」——热路径更不该偷偷跑。

所以播放侧**只写标记**：`relearn_<平台> = 时间戳`。

### 2. 重学只测一个平台

`runMatrix` 新增 `platforms` 参数（默认 `PLATFORM_LABELS`，原行为不变），进度分母改为
`sources.size * platforms.size`，循环改用传入平台：

| 场景 | 请求量 |
| --- | --- |
| 平台矩阵（全量） | 源数 × 5 |
| 重学一个平台 | 源数 × 1 |

修一个平台的结论，不必付整张矩阵的代价。

### 3. 结论要被新数据取代，而不是叠着

- `record()` 写入某平台新结论时，一并删 `relearn_<平台>` 与 `expired_<平台>`；
- `clearRelearn()` 单独清（防御 `picks` 为空、该平台本次没来得及写）；
- 否则会出现「面板还挂着红字『首选已失效』，但偏好其实已经是新的」——自相矛盾。

## 三、实现清单

| 层 | 文件 | 变更 |
| --- | --- | --- |
| 自检 | `MusicSourceSelfCheck.kt` | `runMatrix(..., platforms = PLATFORM_LABELS)`；`total = sources.size * platforms.size`；循环改 `platforms` |
| 偏好 | `MusicSourcePreference.kt` | `KEY_RELEARN_PREFIX`；撤销时写 `relearn_`；`pendingRelearn` / `clearRelearn`；`record` 清 `relearn_`+`expired_`；`clear` 连带清 |
| 面板 | `MusicEcosystemSheet.kt` | `relearnTargets` / `relearning` 状态；「待重学：QQ · 酷狗（只测该平台，不动其它结论）」+「重学 QQ」；跑完刷新 `prefLine`、`relearnTargets`、写日志 |

面板交互顺序：失效红字 → 待重学行 → 按钮。一次只测列表第一个平台，跑完可再点下一个（不并发，避免请求叠加）。

## 四、验证（无编译条件下）

- 静态测试 `tools/test_round349_pick_relearn.py`：
  - `runMatrix` 的 `platforms` 默认值与分母计算；
  - `pendingRelearn`/`clearRelearn`/`record` 清理三处键操作；
  - **播放侧零重学**（`MusicSourceScheduler`/`MusicPlaybackResolver` 内不出现 `runMatrix` 调用）；
  - 面板状态与按钮接线；
- R109–R118 十轮回归全 PASS。

## 五、边界与风险

1. **未编译、未真机**：`runMatrix` 多一个默认参数，调用点全部兼容（默认值），但真机需确认重学按钮在
   「矩阵运行中 / 全部自检中」确实被禁用（`enabled` 条件已串上）。
2. **一次只重学一个平台**，多平台失效要点多次；这是为「请求量可控」付的代价。
3. **重学用同一关键词**（`KEYWORD = "晴天"`）：单曲测量仍是快照，只是更新了一点。
4. **不自动**：用户不点就一直是「按到达顺序」——这是有意的，避免应用在后台自行发网络请求。
5. 未新增依赖 / 权限 / Service / 资产；版本仍 2.6 / 26；工具中心 125 项；未运行 Gradle。

## 六、下一轮接口

- **批量重学**：`pendingRelearn` 已返回列表，加一个「全部重学」串行循环即可（代价 = 平台数 × 源数）；
- **后台延迟重学**：撤销时写标记 + `WorkManager` 在充电/空闲时跑，用户无感（需新增依赖，得先确认）；
- **按失败率而非次数**：`miss_` 目前只存连续次数。
