# ROUND309 · R79 GitHub 开源清单生活技能直移报告

日期：2026-12-24
工程：`/home/user/Doubao/chats/38458298403296514/src`
版本：清风工具箱 v2.6（`versionCode 26`，未变更）
上游清单：Voyage 1.1.4 GitHub 开源项目清单（733 条依赖，153 个 GitHub 仓库 + 手写许可资产）

> 合规声明：按用户长期约束，**本轮未运行任何 Gradle 任务（sync / compile / test / assemble / package / build）**，也未启动模拟器或真机。所有结论来自源码静态核对、上游脚本/源码离线对照与资产解析，**不能替代编译与真机验证**。

## 一、目标与范围

用户先前要求按 Voyage 1.1.4 清单继续移植生活功能，曾误走“反编译 Voyage APK 查快递/金价/油价在线接口”方向，被用户明确纠正：“不是叫你找github开源项目清单上的吗吗”。随后用户以“生活技能移植”确认方向：**从已提取的 GitHub 开源项目清单里选未落地的生活类上游直接移植，不搬 Voyage 在线接口**。

### 候选与取舍

| 候选（Voyage GitHub 清单） | 结论 |
|---|---|
| 1. `SylarLong/iztro`（紫微斗数排盘） | **本轮落地**：`life_skill/ziwei` |
| 2. `bopo/najia`（六爻纳甲 + 周易卦辞） | **本轮落地**：`life_skill/najia` |
| 3. `qjngbac/FoodGuard` + `AndyZhuang/opencosmetics`（配料/成分/INCI） | **本轮落地**：`life_skill/ingredient` |
| 4. `Petterpx/FloatingX`（悬浮窗底座） | 未纳入本轮（系统悬浮窗/权限与生活技能语义不同） |
| 5. `Z-Anatomy`（3D 人体解剖） | 未纳入本轮（大体积 3D 模型与许可/体积评估另行处理） |

上游事实核对（本地克隆于 `/home/user/qf_upstream_r79/`）：
- iztro：仓库 `https://github.com/SylarLong/iztro`，`git describe` 为 `v2.6.5`，MIT（Copyright (c) 2023 All Contributors）。
- najia：`https://github.com/bopo/najia`，`pyproject.toml` version `2.0.1`，commit `9cf1191`，MIT（Copyright (c) 2019, najia）。
- FoodGuard：`https://github.com/qjngbac/FoodGuard`（注意是 `qjngbac`，不是 `qgngbac`），tag `v1.0.8`，`app/pubspec.yaml` version `1.0.8+9`，MIT（Copyright (c) 2026 qjngbac）。
- opencosmetics：`https://github.com/AndyZhuang/opencosmetics`，`package.json` version `1.0.0`，commit `e3d879c`，MIT（Copyright (c) 2026 open-cosmetics contributors）。
- FoodGuard 库内 `knowledge_meta` 实际值：`knowledge_version=20261001-2`、`data_quality=SEED（种子数据，未经官方原文逐条核对）`，`source_summary` 明确标注“种子整理表（待与 GB 2760-2024 / JECFA / IARC 官方文本核对）”。因此页面与文档必须标注种子数据与参考边界，不能写成官方权威数据。

## 二、交付清单

### 1. 新增代码（7 个文件，2,085 行）

| 文件 | 行数 | 作用 |
|---|---:|---|
| `life/ZiweiEngine.kt` | 195 | QuickJS 独立 HandlerThread 载入 iztro 2.6.5 UMD，调用 `astro.bySolar(...).horoscope(...)` 并投影 JSON；20 秒超时；`close()` 销毁上下文 |
| `life/ZiweiScreen.kt` | 233 | 生日/性别/13 时辰/闰月调整表单；自动排盘；命盘概览、流运六阶段、十二宫卡片；生辰参数本地保存 |
| `life/NajiaEngine.kt` | 354 | 逐函数移植 najia：64 卦/纳甲/寻世/认宫/六亲/伏神/变卦/六神/旬空；`lunar 1.7.9` 取日干支与旬空；读 `najia_guaci.json` |
| `life/NajiaScreen.kt` | 123 | 六爻选择器（`[2,2,1,2,4,2]` 默认样例）、装卦排盘、六爻盘、变卦与卦辞 |
| `life/IngredientEngine.kt` | 906 | FoodGuard DB 只读加载、配料解析、添加剂/原料匹配、AP 扣分、NOVA 分类、过敏原、定级与 `ruleAdjust`、产品种子查库、opencosmetics INCI 双向查询 |
| `life/IngredientScreen.kt` | 261 | 食品配料/化妆品 INCI 双页签；条码/产品名查库；评分卡、添加剂明细、过敏原、逐项识别、数据库版本与 SEED 声明 |
| `life/LifeSkillScreen.kt` | 13 | 按 `toolId` 调度三个页面 |

### 2. 接线修改（4 个既有文件）

- `ui/QfRoutes.kt`：新增 `LIFE_SKILL_PREFIX`、`LIFE_SKILL_ZIWEI`、`LIFE_SKILL_NAJIA`、`LIFE_SKILL_INGREDIENT`、`LIFE_SKILL_TOOL_IDS`。
- `ui/MainScreen.kt`：新增 3 个 `composable(QfRoutes.LIFE_SKILL_*)` 目的地。
- `MainActivity.kt`：`sanitizeRoute()` 增加 `isLifeSkill`，只放行 `life_skill/<合法 id>`。
- `ui/screens/ToolsScreen.kt`：新增 3 个 `ToolItem`（`AutoAwesome`/`Explore`/`Science`，分类“生活”、badge“开源移植”、offline=true）。

### 3. 资产与许可

| 资产 | 字节 | SHA-256 | 许可副本 |
|---|---:|---|---|
| `assets/life/iztro-2.6.5.min.js` | 481,968 | `bbd57604b2d167676295e5f68da0fc41b6a5855980b8377a3f1b072a178fed79` | `licenses/iztro-MIT.txt` ↔ `assets/licenses/IZTRO_MIT.txt` |
| `assets/life/najia_guaci.json` | 59,237 | `71fb0b17c6aaed938e038b0146a058ae1ae259a58860f76c361ca42c70d1f30` | `licenses/najia-MIT.txt` ↔ `assets/licenses/NAJIA_MIT.txt` |
| `assets/life/foodguard.db` | 3,874,816 | `48408ef31450fb7aac2d2d9044b2d572a862ab6ad56c9333c7d4d3edb918370c` | `licenses/FoodGuard-MIT.txt` ↔ `assets/licenses/FOODGUARD_MIT.txt` |
| `assets/life/inci_zh_map.json` | 587,773 | `8f0e8119b662d26994295d011473833385badc27c6f05af16bc35f6df95ee106` | `licenses/opencosmetics-MIT.txt` ↔ `assets/licenses/OPENCOSMETICS_MIT.txt` |

- iztro JS 取自 npm 包 `iztro@2.6.5` 的 `dist/iztro.min.js`（unpkg 下载到 `/home/user/qf_upstream_r79/iztro_dist/` 后复制进工程，原样未改）。
- najia 卦辞由上游 `najia/data/guaci.pkl` 转 JSON，62 条；上游缺 `艮为山`、`雷风恒`，未补写。
- 四组许可在 `licenses/` 与 `assets/licenses/` 两处内容一致（sha256 成对相等）。

### 4. 文档与公告

- `CHANGELOG_v2.6_R79.md`
- 本报告 `reports/ROUND309_R79_LIFE_SKILL_OPEN_SOURCE_20261224.md`
- `README.md`：当前版本改为 R79 摘要并链接 CHANGELOG
- `core/AppVersion.kt`：R79 公告置顶
- `ui/screens/OpenSourceScreen.kt`：R79 分组（4 个上游）
- `THIRD_PARTY_NOTICES.md`：第四十节
- 经验：`/home/user/.doubao/agent_mode/workspace/experience/qingfeng-toolbox-r79-life-skill-open-source-port.md`
- 长程图谱：`.long-horizon/brain/` 新增 R79 节点并追加 `graph-index.json`

## 三、实现要点与边界

### 1. 紫微斗数：直接执行上游脚本而非重写算法

- 复用工程已有 QuickJS wrapper（`com.whl.quickjs.android.QuickJSLoader` / `com.whl.quickjs.wrapper.QuickJSContext`），另起 `HandlerThread("QuickJS-Ziwei")`，所有 JS 调用经 `onJsThread` + `CountDownLatch`（20s）调度。
- 踩坑预防：QuickJS wrapper 必须设置 `setConsole`，且 UMD 需要 `self`/`window`，故先 eval `var self = globalThis; var window = globalThis;`；`iztro.version` 实测存在且等于 `2.6.5`，可用于加载校验。
- iOS/Android 不受影响的纯离线脚本；仅当用户点“开始排盘”才加载资产，失败清空 `chart` 并显示错误。
- 本页不做命理预测生成，只展示上游排盘/流运数据；命理内容仅供传统文化参考。

### 2. 六爻纳甲：逐函数移植 + 日期交给 lunar

- `NajiaEngine` 为 Kotlin `object`，全部为纯函数（无状态，仅卦辞缓存）。
- 日期：`Solar.fromYmd(y,m,d).lunar.getDayInGanZhi()` / `getDayXunKong()`；本地 `xKong` 兜底。
- 默认样例 `[2,2,1,2,4,2]`：mark `001000`、世 5 应 2、兑宫、地山谦、伏神兑为泽（位 1/二爻）；变卦水山蹇（变卦宫兑）。
- 上游卦辞仅 62 条，页面会显示“上游 bopo/najia 2.0.1 的 guaci 数据未收录此卦”，不编造。
- 六爻选择器原本 `老阳 ○ / 老阴 ×` 在窄屏四等分容易被压缩，已缩短为“老阳/少阳/少阴/老阴”，`weight` 调整为 0.14 + 4×0.215，并在说明文字写明动爻含义。

### 3. 配料成分分析：离线库 + Kotlin 重写核心 + 明确不含项

- DB 首次复制到 `filesDir/foodguard_r79_20261001_2.db`，`OPEN_READONLY` 打开，读完关闭；`IngredientEngine` 的 `Loaded` 缓存只保留在进程内。
- 解析/匹配/扣分/NOVA/过敏原/定级与上游 Dart 代码逐段对照（见 CHANGELOG 第三节）。为适配 Android 无 Dart runtime，采用 Kotlin 重写而不是嵌入 Flutter 引擎。
- 范围裁剪：只处理配料表，**不移植**营养评分、食品类别合规、人群建议、个人过敏原订阅；得分公式为 `100 - (AP + 加工度)`，硬规则降档差额显示为“规则兜底”（`ruleAdjust`）。
- 已知种子库字段质量：`SEED`，因此页面显示“仅作筛查参考”，并在报告/开源页/公告/第三方声明重复说明。
- 化妆品 INCI：仅对照 `zh_inci_map.json`，不含化妆品规则评分。

## 四、验证记录

1. **Kotlin 词法/括号**：Python 去字符串、字符、单行/块注释、三引号后检查 7 个文件括号配对，全部通过；共 2,085 行；无 `TODO`。
2. **路由/工具计数**：`QfRoutes` 三常量 + id 集合；`MainScreen` 三 `composable`；`MainActivity` 白名单；`LifeSkillScreen` 三 `when` 分支；`ToolsScreen` 118 个 `ToolItem`、路由去重后 118 个、R79 条目 3 个（`AutoAwesome`/`Explore`/`Science` 均在文件已有图标使用列表内）。
3. **iztro Node 验证（Node 22.24）**：
   - `iztro.version = 2.6.5`；
   - `astro.bySolar('2000-8-16', 2, '男', true, 'zh-CN')` 返回 12 宫、`木三局`、命主破军、身主文昌、命宫午/身宫戌；
   - `horoscope('2026-12-24')` 返回 decadal/yearly/age/monthly/daily/hourly 六项，均含 `index`、`heavenlyStem`、`earthlyBranch`、`mutagen`、`palaceNames`；
   - 检查了 `horoscope.decadal.index=6` 指向本命 `palaces[6]`（福德），与页面“入福德宫”投影逻辑一致（`palaceNames` 是大限十二宫重命名表，不用于本命宫名）。
4. **najia 全量对照**：
   - Kotlin 常量表与上游 `const.py` 逐项比较：64 卦、8 纳甲、GUA5、ZHI5、KONG、YAOS、LIUHE、QING6、XING5、SHEN6、GUAS 全一致；
   - Python 按 `NajiaEngine.kt` 逻辑镜像与上游 `Najia(verbose=2).compile` 在 4,096 组爻值上逐项比较 mark、世应、卦宫、卦名、六亲五行、卦性、伏神（卦名/位次/六亲五行）、变卦（卦名/码/宫/六亲五行）全部通过；
   - 六神：10 个日干首字与上游 `get_god6` 一致；旬空：60 甲子与上游 `xkong` 一致；
   - 样例 `[2,2,1,2,4,2]` 上游输出：`地山谦`、`兑`、世 5 应 2、伏神 `兑为泽`、`seat=[1]`、变卦 `水山蹇`，与 Kotlin 逻辑一致。
5. **FoodGuard 数据库/常量**：
   - 表列名与 SQL 对照：`additive(id,ins_code,name_zh,function_class,risk_level,default_penalty,risk_reason_zh,population_flags,is_illegal)`、`additive_alias(additive_id,alias)`、`raw_material(keyword,category,allergen_code)`、`allergen(code,name_zh,aliases)`、`nova_marker(keyword,weight)`、`knowledge_meta(key,value)`、`food_product_seed(barcode,name_zh,brand,ingredients_text,nova_group)` 均存在；
   - 行数：additive 559、alias 654、raw_material 405、allergen 10、nova_marker 62、product_seed 3012；`knowledge_version=20261001-2`；`data_quality=SEED（种子数据，未经官方原文逐条核对）`；
   - 对照 `scoring_constants.dart` 核对位置因子、数量系数、叠加表、混合甜味剂 +2、类别名单项 +2、AP 上限 70、NOVA 1–4 扣分 0/2/6/12、长配料 +3 上限 15、定级阈值与 B- 触发词；
   - **静态复核修复**：初稿曾把 NOVA 组号直接当扣分（1–4），已改为映射 0/2/6/12；同时新增 `ruleAdjust` 记录硬规则降档差额，保证“分数 = 100 - 添加剂 - 加工度 - 规则兜底”。
6. **INCI**：9,362 条、无空值；抽样 `透明质酸钠→SODIUM HYALURONATE`、`烟酰胺→NIACINAMIDE`、`甘油→GLYCERIN`、`水→AQUA`、`维生素E→TOCOPHEROL` 正确。
7. **未做**：未运行 Gradle（编译/单测/打包）、未真机/模拟器、未截图；未实际执行 Kotlin/Compose 运行期；未编译验证 `OutlinedTextField(minLines)`、QuickJS 脚本加载耗时、Compose 布局与 `LifeChip` 在真实字体下的宽度，均待用户授权编译后验证。

## 五、风险与后续

- **编译前最大不确定项**：`ZiweiEngine` 在 QuickJS 中载入 481KB UMD 的耗时、内存与 `iztro` 是否使用 QuickJS 未实现的 Web API（Node 下已可运行，但 QuickJS 的 ES2020 支持度需实机验证）；`13` 时辰映射与 iztro 的 `timeIndex` 是否逐项对应（上游 0 早子、1 丑…11 亥、12 晚子，已在表中按此标注）。
- **首屏性能**：`IngredientScreen` 进入即自动分析示例，会触发 3.7MB DB 首次复制 + SQLite 加载；若低端机卡顿，可改为点击按钮后加载或进度占位。当前用 `Dispatchers.IO` 避免主线程 IO，但 Compose 首次组合仍会创建 `IngredientEngine`（仅构造，不加载 DB）。
- **数据质量**：FoodGuard 种子数据仅供参考，不可作为食品安全/医疗结论；如后续要正式使用，应替换为经核对的 GB 2760-2024 / JECFA / IARC 数据并补营养/合规模块。
- **未纳入**：FloatingX、Z-Anatomy、完整营养评分/合规模块、opencosmetics 规则画像、Voyage 在线接口。
- 下一步需用户明确授权后再运行 Gradle 编译/单测/打包，并做真机三页验收（紫微排盘、六爻默认样例、配料示例与产品查库）。