# ROUND348 · R118 首选源自愈（过期 + 连续失败撤销）

- 日期：2026-12-26
- 版本：v2.6 / versionCode 26（未递增），工具中心 125 项
- 约束：未获「允许编译」→ 未运行 Gradle 编译 / 测试 / 打包 / 真机；本轮为源码 + 静态核对 + 状态机复刻验证

## 1. 做了什么

| 层 | 文件 | 变更 |
| --- | --- | --- |
| 偏好 | `media/MusicSourcePreference.kt` | `MAX_AGE_MS=7d`、`best` 超期返 null、`rawBest`、`isStale`、`FAILURE_THRESHOLD=2`、`noteFailure`（只记首选、满阈撤销、写 `expired_`）、`noteSuccess`（清零）、`expiredNotes`；`clear` 连带清 miss/expired；`summary` 标「（已过期）」 |
| 调度 | `media/MusicSourceScheduler.kt` | `recordProbeSuccess` → `noteSuccess`；`recordProbeFailure` → `noteFailure` + 撤销时写 `scheduler.preference/revoked` trace |
| 面板 | `media/MusicEcosystemSheet.kt` | 常驻行下方红字「首选已失效 · … · 跑一次平台矩阵可重新学习」 |
| 公告 | `core/AppVersion.kt` | `ANNOUNCEMENT_BODY_2026_12_26_R118` + 列表项（置 R117 之上） |
| 致谢 | `ui/screens/OpenSourceScreen.kt` | 新分组「R118 首选源自愈」3 条 |
| 文档 | `README.md`、本文件、`CHANGELOG_v2.6_R118.md` | 轮次条目、设计、边界 |
| 测试 | `tools/test_round348_preference_selfheal.py`（新） | 过期/阈值/只记首选/清零/不删候选/trace/面板 + `check_common` |

## 2. 怎么验的（可复现）

```bash
cd /home/user/Doubao/chats/38458298403296514/src
python3 tools/test_round348_preference_selfheal.py
for t in 339 340 341 342 343 344 345 346 347; do python3 tools/test_round${t}_*.py; done
/home/user/.local/bin/lh validate
python3 /home/user/Doubao/chats/38443900363289858/长任务门禁.py --project .long-horizon --can-stop
```

状态机复刻（Python）三条用例：

| 用例 | 输入序列 | 期望 |
| --- | --- | --- |
| 非首选脚本失败 | 首选=墨澜，失败=星澜 | 不写 miss，偏好保留 |
| 首选连续两次失败 | 首选=墨澜，失败=墨澜 ×2 | 第 2 次撤销偏好，写 expired |
| 中间成功一次 | 失败/成功/失败 | 不撤销（只有「连续」算） |

## 3. 关键判断

1. **为什么只给首选记账**：脚本数量随用户安装增长，给每个都记 miss 会让存储与排查成本无序增长；
   而且只有「首选坏了」才会真正让每首歌变慢。
2. **为什么阈值是 2**：1 次会把偶发抽风（DNS、瞬时 429）误判成坏源；3 次则要连坏三首才修，用户体感已经明显。
3. **为什么撤销不删候选**：调度层只决定次序，删候选属于过滤逻辑；留着坏源当兜底，
   即使所有「好源」本次都失败，仍有东西可试。
4. **为什么要 `rawBest`**：只删键不记来由，面板会静默变空，用户会以为「从没学过」而不是「学过的结论失效了」。
5. **为什么 7 天**：无数据支撑，取「远长于一次会话、又短于上游大改周期」的经验值；写进边界，不假装是调优结果。

## 4. 没做 / 风险

- **未编译、未真机**：失败热路径多一次 SharedPreferences 读+写；需确认真机失败密集时不掉帧、
  `revoked` 只在真撤销时出现。
- 面板失效提示**非实时**（composable 求值，下次打开才刷新）。
- 撤销后**不自动重学**，只回到到达顺序；重学仍需手动跑矩阵。
- 未新增依赖 / 权限 / Service / 资产；版本仍 2.6 / 26；工具中心 125 项。

## 5. 长程节点

`.long-horizon` 新增 task / decision / lesson / milestone 节点，`lh validate` 与门禁结果见收尾。
