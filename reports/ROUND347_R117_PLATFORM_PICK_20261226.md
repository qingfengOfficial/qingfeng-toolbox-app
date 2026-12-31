# ROUND347 · R117 每平台首选源（矩阵结论 → 播放调度）

- 日期：2026-12-26
- 版本：v2.6 / versionCode 26（未递增），工具中心 125 项
- 约束：未获「允许编译」→ 未运行 Gradle 编译 / 测试 / 打包 / 真机；本轮为源码 + 静态核对 + 排序逻辑复刻验证

## 1. 做了什么

| 层 | 文件 | 变更 |
| --- | --- | --- |
| 自检结果 | `media/MusicSourceSelfCheck.kt` | `SelfCheckOutcome.resolveMs`（只算 musicUrl 段，默认 0 保持兼容）；`probePlatform` 填 `cost`；新增 `PlatformPick`、`picks(outcomes)`、`summarizePicks(picks)` |
| 偏好存储 | `media/MusicSourcePreference.kt`（新） | `record` / `best` / `rankOf` / `scriptNameOf` / `summary` / `clear`；`pref_<平台>` + `learned_at` |
| 调度排序 | `media/MusicSourceScheduler.kt` | `Decision` 增 `scriptRank`；排序链在 `score` 之后、`index` 之前插入 `thenBy { scriptRank }`；trace 追加 `/脚本名(pref)` |
| 面板 | `media/MusicEcosystemSheet.kt` | 矩阵结束后 `picks → record → 刷新摘要`；结果区每平台一行「首选 · …」；常驻「首选源：…」一行；「清空首选」按钮 |
| 公告 | `core/AppVersion.kt` | `ANNOUNCEMENT_BODY_2026_12_26_R117` + 列表项（置 R116 之上） |
| 致谢 | `ui/screens/OpenSourceScreen.kt` | 新分组「R117 每平台首选源」3 条 |
| 文档 | `README.md`、本文件、`CHANGELOG_v2.6_R117.md` | 轮次条目、设计、边界 |
| 测试 | `tools/test_round347_platform_pick.py`（新） | 排序键位置、scriptNameOf、清理逻辑、面板接线 + `check_common` |

## 2. 怎么验的（可复现）

```bash
cd /home/user/Doubao/chats/38458298403296514/src
python3 tools/test_round347_platform_pick.py     # PASS R117
for t in 339 340 341 342 343 344 345 346; do python3 tools/test_round${t}_*.py; done   # 全 PASS
/home/user/.local/bin/lh validate
python3 /home/user/Doubao/chats/38443900363289858/长任务门禁.py --project .long-horizon --can-stop
```

排序逻辑复刻（Python）样例输入：

| 源 | 平台 | 取链耗时 | 结果 |
| --- | --- | --- | --- |
| 星澜聚合音源 | QQ | 5320ms | 候选 |
| 墨澜聚合音源 | QQ | 1180ms | **选为首选** |
| 星澜聚合音源 | 酷狗 | 失败 | 无可用源 |
| 星澜聚合音源 | 网易云 | 失败 | 无可用源 |

输出：`QQ → 墨澜聚合音源（1180ms，2/2 可用）`、`酷狗 → 无可用源`、`网易云 → 无可用源`。
即：按**取链耗时**选，而不是按到达顺序。

## 3. 关键判断

1. **为什么改调度器而不是 `resolveUrlAll`**：候选最终都要过 `probeCandidates → MusicSourceScheduler.plan` 重排，
   在 `resolveUrlAll` 里排一次会被 plan 再排一次覆盖；改在 plan 里才是生效层。
2. **为什么排序键排在 `score` 之后**：调度器的 `score` 是**平台**健康度。跨平台时它已分出胜负；
   同平台时它相同，此时 `scriptRank` 才起作用。放在 `score` 之前会让「QQ 的首选」压过「酷狗的健康源」，是错的。
3. **为什么排在 `coolingDown` 之后**：首选脚本正在熔断冷却，硬拉最前会白烧一轮 8s 探测预算。
4. **为什么只存第一名**：矩阵只跑一首样例曲（「晴天」）。存全序等于把噪声当结论。
5. **为什么用 `resolveMs` 而不是 `elapsedMs`**：搜索走原生接口，与脚本无关；用整次耗时会选中「搜索快」而非「取链快」的源。

## 4. 没做 / 风险

- **未编译、未真机**：排序链多一位是本轮唯一改到播放热路径的地方。真机需确认：
  `scheduler.plan` trace 出现 `(pref)`；首选源不可用时仍能回退其它脚本；首屏起播时延无明显变化。
- 偏好**不会自动过期**（只存 `learned_at` 供显示）；上游恢复/劣化后需重跑矩阵。
- 只存首选一名；原生/跨源候选不参与；不改并发上限、不改 8s 单源超时、不改 220ms 收集窗口。
- 未新增依赖 / 权限 / Service / 资产；版本仍 2.6 / 26；工具中心 125 项。

## 5. 长程节点

`.long-horizon` 新增本轮 task / decision / lesson / milestone 节点，`lh validate` 与门禁结果见收尾。
