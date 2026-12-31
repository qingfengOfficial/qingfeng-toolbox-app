# ROUND346 · R116 平台矩阵自检（每源 × 每平台）

- 日期：2026-12-26
- 版本：v2.6 / versionCode 26（未递增），工具中心 125 项
- 约束：未获「允许编译」→ 未运行 Gradle 编译 / 测试 / 打包 / 真机；本轮为源码 + 静态核对 + 文案逻辑复刻验证

## 1. 做了什么

| 层 | 文件 | 变更 |
| --- | --- | --- |
| 自检核心 | `media/MusicSourceSelfCheck.kt` | 新增 `PLATFORM_LABELS`、`aliasesOf`、`runMatrix(context, sources, keyword, onProgress)`、`private probePlatform(...)`、`summarizeByPlatform(...)`、`shortReason(...)`、`summarizeMatrix(...)`；`run()`/`runAll()`/`summarize()` 未改动（零回归面） |
| 面板 | `media/MusicEcosystemSheet.kt` | 动作行新增「平台矩阵」按钮（与更新全部/全部自检互斥禁用）；新增 `matrixRunning/matrixProgress/matrixLines/matrixOpen` 状态、逐格进度行、每平台结果行、「收起矩阵」；结束写一条 LX 日志 |
| 公告 | `core/AppVersion.kt` | `ANNOUNCEMENT_BODY_2026_12_26_R116` + 列表项（置 R115 之上） |
| 致谢 | `ui/screens/OpenSourceScreen.kt` | 新分组「R116 平台矩阵自检」3 条（LX 脚本协议 / 平台别名归一 / 分母口径与逐格进度） |
| 文档 | `README.md`、本文件、`CHANGELOG_v2.6_R116.md` | 轮次条目与设计/代价/边界 |
| 测试 | `tools/test_round346_platform_matrix.py`（新） | 静态断言 + `check_common` 全套 |

## 2. 怎么验的（可复现）

```bash
cd /home/user/Doubao/chats/38458298403296514/src
python3 tools/test_round346_platform_matrix.py      # PASS R116
python3 tools/test_round345_catalog_signature.py    # PASS R115
for t in 339 340 341 342 343 344; do python3 tools/test_round${t}_*.py; done   # 全 PASS
/home/user/.local/bin/lh validate                   # 图谱校验
python3 /home/user/Doubao/chats/38443900363289858/长任务门禁.py --project .long-horizon --can-stop
```

## 3. 关键判断

1. **为什么不改造「全部自检」**：它「首个成功即返回」是刻意的（省请求、够回答「能不能播」）。矩阵是另一个问题，
   合成一个按钮会让每次自检的请求量无条件 ×5，且结果无法再用一句话说清。
2. **分母只算声明了该平台的源**：未声明属覆盖范围问题，不是故障。混进分母会得出「3 个源里 2 个坏了」的错误结论。
3. **别名归一**：`tx`/`qq`、`kw`/`kuwo` 是 LX 协议历史遗留的写法差异，不归一 QQ 会被拆成两列、分母也算错。
4. **列顺序固定**：跟随脚本声明顺序会导致每次重跑排版跳动，固定在 `PLATFORM_LABELS`。
5. **失败原因压 14 字**：360dp 一行放不下「脚本 10s 内没有回结果」，卡片上只显示分类词，完整原因仍在「上次自检」里。

## 4. 没做 / 风险

- **未编译、未真机**：矩阵实际耗时（3 源约 15 格 × 2 次上游请求）、面板四个动作按钮在 360dp 是否换行、
  逐格进度刷新是否跟手，都需真机验收。
- 未持久化矩阵结果（一次性诊断视图）；未做单格重试；未做导出。
- 上游当日实测仅 QQ 可取链，真机上矩阵大概率「QQ 绿、其余红」——这是上游状态，不是实现缺陷。
- 未新增依赖 / 权限 / Service / 资产；版本仍 2.6 / 26；工具中心 125 项。

## 5. 长程节点

`.long-horizon` 新增本轮 task / decision / lesson / milestone 节点，`lh validate` 与门禁结果见收尾。
