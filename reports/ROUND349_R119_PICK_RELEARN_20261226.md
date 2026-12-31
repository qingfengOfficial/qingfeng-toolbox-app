# ROUND349 · R119 失效后一键重学（单平台、面板触发）

- 日期：2026-12-26
- 版本：v2.6 / versionCode 26（未递增），工具中心 125 项
- 约束：未获「允许编译」→ 未运行 Gradle 编译 / 测试 / 打包 / 真机；本轮为源码 + 静态核对

## 1. 做了什么

| 层 | 文件 | 变更 |
| --- | --- | --- |
| 自检 | `media/MusicSourceSelfCheck.kt` | `runMatrix` 增 `platforms: List<String> = PLATFORM_LABELS`；`total = sources.size * platforms.size`；循环改 `platforms` |
| 偏好 | `media/MusicSourcePreference.kt` | `relearn_<平台>` 标记（撤销时写）；`pendingRelearn` / `clearRelearn`；`record` 清 `relearn_`+`expired_`；`clear` 连带清 |
| 面板 | `media/MusicEcosystemSheet.kt` | `relearnTargets`/`relearning` 状态；「待重学：…」+「重学 QQ」按钮；跑完刷新摘要、标记与日志 |
| 公告 | `core/AppVersion.kt` | `ANNOUNCEMENT_BODY_2026_12_26_R119` + 列表项（置 R118 之上） |
| 致谢 | `ui/screens/OpenSourceScreen.kt` | 新分组「R119 失效后一键重学」3 条 |
| 文档 | `README.md`、本文件、`CHANGELOG_v2.6_R119.md` | 轮次条目、设计、边界 |
| 测试 | `tools/test_round349_pick_relearn.py`（新） | 平台过滤、标记读写、播放侧零请求、面板接线 + `check_common` |

## 2. 怎么验的（可复现）

```bash
cd /home/user/Doubao/chats/38458298403296514/src
python3 tools/test_round349_pick_relearn.py
for t in 339 340 341 342 343 344 345 346 347 348; do python3 tools/test_round${t}_*.py; done
/home/user/.local/bin/lh validate
python3 /home/user/Doubao/chats/38443900363289858/长任务门禁.py --project .long-horizon --can-stop
```

## 3. 关键判断

1. **为什么不在撤销点直接重学**：撤销在播放失败热路径，重学会占用 8s 探测预算，且此刻网络通常最差，结论失真。
2. **为什么单平台**：修一个平台不必付「源数 × 5」的代价；`platforms` 参数默认全量，原调用点零改动。
3. **为什么 record 要清 expired**：否则面板会同时显示「首选已失效」和「首选源：QQ 墨澜」，自相矛盾。
4. **为什么不自动**：应用不应在后台自行发网络请求；且用户对请求量敏感（R116 已把矩阵做成单独入口）。
5. **为什么复用 `probePlatform`**：失败分类、关键词、别名归一都只有一套，避免「矩阵说失败、重学说成功」。

## 4. 没做 / 风险

- **未编译、未真机**：需确认重学按钮在矩阵/全部自检运行中被禁用（`enabled` 已串条件）。
- 一次只重学一个平台，多平台失效需多次点击；重学仍是单曲快照。
- 未新增依赖 / 权限 / Service / 资产；版本仍 2.6 / 26；工具中心 125 项。

## 5. 长程节点

`.long-horizon` 新增本轮 task / decision / lesson / milestone 节点，`lh validate` 与门禁结果见收尾。
