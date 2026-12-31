# 清风工具箱 v2.6 · R79 变更记录（GitHub 开源清单生活技能直移）

日期：2026-12-24
版本：`versionName = "2.6"`、`versionCode = 26`（保持不变）
范围：按用户纠正，**不再反编译 Voyage APK 或搬运其在线接口**；从 Voyage 1.1.4 已提取的 GitHub 开源项目清单中选取生活类上游，直接移植 3 个离线生活技能：紫微斗数（iztro）、六爻纳甲（najia）、配料成分分析（FoodGuard + opencosmetics）。

> 重要：按用户长期约束，**本轮未运行 Gradle / compile / assembleRelease / 打包 / 构建**。以下为源码、离线资产、路由、许可与文档交付；静态核对与上游脚本抽样验证不能替代编译与真机验证。

## 一、新增工具（工具中心 115 → 118）

| 工具 | 路由 / 调度 ID | 上游 | 本地能力 |
|---|---|---|---|
| 紫微斗数 | `life_skill/ziwei` | `SylarLong/iztro` 2.6.5（MIT） | `ZiweiEngine.kt` 在独立 QuickJS 线程原样执行上游 UMD 脚本 `iztro-2.6.5.min.js`，支持 1900–2100 公历生日、男/女、13 时辰、闰月调整；页面展示命盘概览、今日大限/流年/小限/流月/流日/流时入宫与四化、十二宫主星/辅煞/杂曜/长生十二神/博士将前岁前/大限；生辰参数与性别本地保存 |
| 六爻纳甲 | `life_skill/najia` | `bopo/najia` 2.0.1（MIT） | `NajiaEngine.kt` 逐函数移植上游 Python 排盘：六爻输入、卦名/卦宫/卦性、世应、六神、六亲与纳甲五行、伏神、变卦与卦辞；日期干支/旬空调用工程已有 `lunar 1.7.9`，默认样例 `[2,2,1,2,4,2]`（地山谦） |
| 配料成分分析 | `life_skill/ingredient` | `qjngbac/FoodGuard` 1.0.8+9（MIT）+ `AndyZhuang/opencosmetics`（MIT） | `IngredientEngine.kt` 首次把 `foodguard.db` 复制到私有目录只读打开：配料表清洗/括号展开/添加剂与原料匹配、AP 扣分、NOVA 1–4 分类、10 类过敏原提示、0–100 参考分与降档兜底；支持条码/产品名查 3,012 条种子产品；同页提供 9,362 条中文名↔INCI 对照 |

新增入口调度：`life/LifeSkillScreen.kt` 根据 `toolId` 调度 `ZiweiScreen` / `NajiaScreen` / `IngredientScreen`。

## 二、上游资产与许可（四项均 MIT）

| 上游 | 版本 / 提交 | 资产 | 大小 / SHA-256（前 16 位） | 许可副本 |
|---|---|---|---|---|
| `https://github.com/SylarLong/iztro` | tag `v2.6.5` | `assets/life/iztro-2.6.5.min.js`（上游单文件 UMD，原样） | 481,968 字节 / `bbd57604b2d16767` | `licenses/iztro-MIT.txt`、`assets/licenses/IZTRO_MIT.txt` |
| `https://github.com/bopo/najia` | `2.0.1`，commit `9cf1191` | `assets/life/najia_guaci.json`（由上游 `najia/data/guaci.pkl` 转 JSON） | 59,237 字节 / `71fb0b17c6aaed93`（62 条） | `licenses/najia-MIT.txt`、`assets/licenses/NAJIA_MIT.txt` |
| `https://github.com/qjngbac/FoodGuard` | tag `v1.0.8`，`pubspec 1.0.8+9` | `assets/life/foodguard.db`（上游 `app/assets/knowledge/foodguard.db` 原样） | 3,874,816 字节 / `48408ef31450fb7a` | `licenses/FoodGuard-MIT.txt`、`assets/licenses/FOODGUARD_MIT.txt` |
| `https://github.com/AndyZhuang/opencosmetics` | `1.0.0`，commit `e3d879c` | `assets/life/inci_zh_map.json`（上游 `lib/zh_inci_map.json` 原样） | 587,773 字节 / `8f0e8119b662d269`（9,362 条） | `licenses/opencosmetics-MIT.txt`、`assets/licenses/OPENCOSMETICS_MIT.txt` |

- 完整 SHA-256：
  - `iztro-2.6.5.min.js`：`bbd57604b2d167676295e5f68da0fc41b6a5855980b8377a3f1b072a178fed79`
  - `najia_guaci.json`：`71fb0b17c6aaed938e038b0146a058ae1ae259a58860f76c361ca42c70d1f30`
  - `foodguard.db`：`48408ef31450fb7aac2d2d9044b2d572a862ab6ad56c9333c7d4d3edb918370c`
  - `inci_zh_map.json`：`8f0e8119b662d26994295d011473833385badc27c6f05af16bc35f6df95ee106`
- 未新增 Maven/Gradle 依赖；紫微复用工程已有 `com.whl.quickjs` wrapper 与 `libquickjs-android-wrapper.so`，六爻复用已有 `cn.6tail:lunar:1.7.9`。
- 卦辞上游仅 62 条，`艮为山`、`雷风恒` 缺失，未自行补写；页面显示“上游未收录此卦”。

## 三、实现说明

### 1. 紫微斗数（`ZiweiEngine.kt` / `ZiweiScreen.kt`）

- QuickJS：`QuickJSLoader.init()` → `HandlerThread("QuickJS-Ziwei")` → `QuickJSContext.create()`；必须先 `setConsole`（否则脚本内 console 调用会抛异常），先 eval `var self = globalThis; var window = globalThis;` 再 eval UMD；通过 `CountDownLatch` 20 秒超时把调用切到 JS 线程。
- 只把上游结果投影为 JSON：命盘基本信息、十二宫星曜/长生十二神/博士将前岁前/大限、`horoscope(targetDate)` 的 `decadal/yearly/age/monthly/daily/hourly`（含 `index`、干支、四化、`palaceNames`）；页面按 `index` 对应本命十二宫名显示“入某宫”。
- 输入校验 1900–2100 有效公历日期；`timeIndex` 0–12 对应早子 00–01 至晚子 23–24；`fixLeap` 控制闰月调整；失败显示错误而不保留旧盘。
- 命理内容在页面注明仅供传统文化参考。

### 2. 六爻纳甲（`NajiaEngine.kt` / `NajiaScreen.kt`）

- 移植内容：`NAJIA`、`GONG8/GUAS`、`GUA5`、`YAOS`、`GUA64`（64 卦）、`QING6/XING5/ZHI5/KONG/LIUHE/SHEN6`；`setShiYao`（寻世诀）、`soul`、`attack`、`unite`、`getType`、`palace`（认宫诀）、`getNajia`、`getQin6`、`hidden`（伏神）、`transform`（变卦）、`getGod6`（日干起六神）与 `xKong` 本地兜底。
- 日期：`Solar.fromYmd(...).lunar.getDayInGanZhi()` / `getDayXunKong()`；输入编码沿用上游 1 少阳、2 少阴、3 老阳动、4 老阴动。
- 页面：六爻选择器自上而下（上爻→初爻）；展示本卦/卦宫/卦性/世应/日干支旬空/动爻/卦码/伏神、六爻盘（六神/世应/六亲干支五行/爻符/动爻/伏神/变爻）、变卦宫位与卦性；默认样例与上游一致输出“地山谦 · 兑宫 · 世 5 应 2 · 伏神兑为泽（伏神位二爻）”，今日日干支随系统日期由 lunar 计算。
- 页面注明六爻内容仅供传统文化参考，不替代现实决策。

### 3. 配料成分分析（`IngredientEngine.kt` / `IngredientScreen.kt`）

- 离线数据库：首次使用时将 `assets/life/foodguard.db` 复制到 `filesDir/foodguard_r79_20261001_2.db`，以 `SQLiteDatabase.OPEN_READONLY` 读取 `additive`(559)、`additive_alias`(654)、`raw_material`(405)、`allergen`(10)、`nova_marker`(62)、`knowledge_meta`(8) 与 `food_product_seed`(3,012)；不联网、不写库。
- 配料解析（对应上游 `ingredient_parser.dart`）：全半角归一、OCR 易错字表、去前缀（配料表/原料与辅料等）与尾部（保质期/生产商/致敏原提示等）、括号感知顶层分隔、复合配料括号递归展开（最多 3 层、位置折扣 0.9）、容器型标题（食品添加剂/复配/香精香料）展开、注解项（百分比/含…/功能类别名/纯拉丁）过滤、百分比提取。
- 匹配（对应 `additive_matcher.dart`）：M1 标准名精确、M2 别名、M3 盐型归一化、OCR 纠偏、M5 包含（长度 ≥4、低风险、占比 ≥0.6）、M6 编辑距离 ≤1（低风险、长度 ≥3）；原料匹配含精确/最长包含/果蔬汁原浆派生/OCR/Levenshtein。
- 扣分（对应 `additive_scorer.dart`）：位置因子 1.40/1.30/1.00/0.80/0.60（有百分比时取 `0.6+%÷25` 与位置因子较大值）、数量放大 1.00/1.05/1.15/1.25、同功能组叠加（甜味剂/着色剂/防腐剂 1.5/4/6，抗氧化剂 1/3/5，其他 0/1/2）、混合甜味剂 +2、只标类别名每个 +2、AP 上限 70。
- 加工度（对应 `nova_classifier.dart`）：NOVA 1–4 分类，扣分 0/2/6/12；配料 ≥20 项再 +3，封顶 15。
- 定级（对应 `scoring_engine.dart` 的配料子集）：`score = round(100 - (AP + 加工度扣分))`；分数档 <40 D、<60 C、<75 B-、≥90 且 AP≤3、无风险≥3、NOVA≤2 为 A、其余 B；risk5 强制 D，AP≥25 / risk4 在前 5 位 / risk4≥2 至少 C，risk4≥1 或 B- 触发词（咖啡因、柠檬黄、日落黄、胭脂红、诱惑红、亮蓝、赤藓红、靛蓝、二氧化钛等）至少 B-；硬规则降档后分数压进同档（D 35 / C 55 / B- 74），降档差额单列为 `ruleAdjust`（页面“规则兜底”），避免明细与总分矛盾。
- 过敏原（对应 `allergen_detector.dart`）：10 类过敏原别名与原料编码检测；保留假朋友排除（甲壳类：虾青素/磷虾油胶囊；鱼类：鱼胶原蛋白/鱼子酱提取物；乳：植物/植脂/人造/椰奶；大豆：豌豆/绿豆/红豆/鹰嘴豆）。
- 产品查库：支持按条码精确或 `name_zh LIKE` 查询 `food_product_seed`，点选回填配料表后分析；库未收录时可手动粘贴配料表。
- 化妆品 INCI：`inci_zh_map.json` 建立中文名→INCI 与 INCI→中文名双向映射；页面按行/逗号查询，未命中显示“未收录”。
- **边界（重要）**：FoodGuard 库内 `data_quality` 自标为 `SEED（种子数据，未经官方原文逐条核对）`，`source_summary` 亦注明添加剂/用量表待与 GB 2760-2024 / JECFA / IARC 官方文本核对；本页与公告均显示此声明。本页只做配料表核心，**未移植**营养评分（需营养成分表）、食品类别合规判定、人群建议与个人过敏原订阅；0–100 分为配料筛查参考分，不等于完整 FoodGuard 总分，不构成食品安全或医疗结论。

## 四、接线与一致性

- `ui/QfRoutes.kt`：新增 `LIFE_SKILL_PREFIX = "life_skill/"`、`LIFE_SKILL_ZIWEI`、`LIFE_SKILL_NAJIA`、`LIFE_SKILL_INGREDIENT` 与 `LIFE_SKILL_TOOL_IDS = setOf("ziwei", "najia", "ingredient")`（静态路由，不新增 `{toolId}` 占位）。
- `ui/MainScreen.kt`：新增 3 个 `composable(QfRoutes.LIFE_SKILL_*)`，调用 `LifeSkillScreen("...", onBack = popBackStack)`。
- `MainActivity.kt`：`sanitizeRoute()` 增加 `isLifeSkill`，仅放行 `life_skill/` + 合法 id；不扩大任意路由访问面。
- `ui/screens/ToolsScreen.kt`：新增 3 个 `ToolItem`（分类“生活”、badge“开源移植”、offline=true，未设 hiddenInGrid）：紫微斗数（`AutoAwesome`）、六爻纳甲（`Explore`）、配料成分分析（`Science`）；工具中心条目 **115 → 118**，无重复路由。
- `core/AppVersion.kt`：新增 R79 公告置顶；`ui/screens/OpenSourceScreen.kt`：新增 R79 开源分组；`THIRD_PARTY_NOTICES.md`：新增第四十节；`README.md`：当前版本摘要切换 R79 并链接本文件。

## 五、静态核对与上游验证

1. **词法/括号**：7 个新增 Kotlin 文件（共 2,085 行，`wc -l`）去字符串/注释后括号配对全部通过；未运行 Kotlin 编译器。
2. **路由与条目**：3 个常量在 `QfRoutes` / `MainScreen` / `MainActivity` / `ToolsScreen` / `LifeSkillScreen` 一致；`ToolItem` 计数 118、路由去重后 118；R79 条目 3 个。新增资源与 8 份许可文件存在性核对通过。
3. **iztro 实测（Node 22）**：`global.self=global` 后 require 上游 UMD，`iztro.version === "2.6.5"`；`astro.bySolar('2000-8-16',2,'男',true,'zh-CN').horoscope('2026-12-24')` 正常返回 12 宫、木三局、命主破军/身主文昌，以及 decadal/yearly/age/monthly/daily/hourly 六个阶段对象（`index`、干支、四化、`palaceNames`），与 `ZiweiEngine.kt` 的 JSON 投影字段一致。
4. **najia 全量对照**：用 Python 将 `NajiaEngine.kt` 逻辑镜像（卦码、寻世、认宫、纳甲、六亲、伏神、变卦、卦性）与上游 `najia` 在全部 `4^6 = 4096` 组爻值上比对通过；常量表与上游 `const.py` 逐项一致（64 卦、8 纳甲、GUA5/ZHI5/KONG/YAOS/LIUHE/QING6/XING5/SHEN6/GUAS）；六神 10 个日干首字、旬空 60 甲子全部一致；样例 `[2,2,1,2,4,2]` 与上游一致（地山谦/兑宫/世 5 应 2/伏神兑为泽 位 1）。
5. **FoodGuard 数据库与常量**：Python `sqlite3` 核对表列名、行数（559/654/405/10/62/3,012 等）、`knowledge_version=20261001-2`、`data_quality=SEED…`；逐项核对 `scoring_constants.dart` 的位置/数量/叠加/AP 上限/NOVA 扣分/硬规则阈值。静态复核中修复一处初稿问题：NOVA 扣分初稿误用组号 1–4 代替 0/2/6/12 映射，已改为按 `kNovaPenalty` 映射，并新增 `ruleAdjust` 显示硬规则降档差额。
6. **INCI 样例**：`inci_zh_map.json` 解析 9,362 条、无空键空值；`透明质酸钠→SODIUM HYALURONATE`、`烟酰胺→NIACINAMIDE`、`甘油→GLYCERIN`、`水→AQUA` 等抽样正确。
7. **修复的静态问题**：`ZiweiScreen` 进度圈加 `size(18.dp)`；`NajiaScreen` 四选一标签缩短为“老阳/少阳/少阴/老阴”并调整权重，避免小屏挤压，`wuXing.takeLast(1)` 替代 `substring(2)`；`IngredientScreen` 引用补 `size` 导入、进度圈改 `Modifier.size(18.dp)`；`IngredientEngine` 原料包含匹配去掉可变变量智能转换风险并补果蔬汁派生识别。

## 六、未做与风险

- **未运行 Gradle 编译/单测/打包，未启动模拟器或真机**；Compose/Material3/QuickJS/SQLite 运行时解析、QuickJS 执行 iztro 的 20 秒超时是否足够、首屏复制 3.7MB 数据库耗时、输入框与 LazyColumn 布局、小屏六爻选择器排版均待授权编译后真机验证。
- 未移植（本轮范围外）：`Petterpx/FloatingX` 悬浮窗底座、`Z-Anatomy` 3D 人体解剖；FoodGuard 营养评分/食品类别合规/人群建议/个人过敏原订阅；opencosmetics 化妆品规则/画像数据；Voyage APK 的在线接口（继续禁止搬运）。
- FoodGuard 种子数据未与官方标准逐条核对，评分与风险提示仅供参考；若需用于生产或健康决策，应先替换/核对正式知识库并补充营养与合规模块。
- 上一轮 R78 及更早未提交改动仍在工作区，本轮仅以 `.long-horizon/` 纳入长程提交时不得 `git add .` 混入工程改动。