# ROUND308 · R78 Voyage 生活功能离线移植报告

日期：2026-12-24
工程：`/home/user/Doubao/chats/38458298403296514/src`
版本：清风工具箱 v2.6（`versionCode 26`，未变更）
参考：`voyage-release-1.1.4-arm64-v8a.apk`

> 合规声明：按用户长期约束，**本轮未运行任何 Gradle 任务（sync / compile / test / assemble / package / build）**。所有结论来自源码静态核对、反编译类字段比对与离线资产解析，**不能替代编译与真机验证**。

## 一、目标与范围

用户指示“继续 / 移植生活功能，你查看 voyages”，并按 long-horizon 长程自主执行。目标是先核对 Voyage 1.1.4 真正的生活分类，再把可离线、可真实本地计算的核心功能按清风现有 Compose + SharedPreferences + `toolItems` 架构移植进 `com.toolbox.allinone`，不编造在线服务结果。

### 1. Voyage 1.1.4 LIFE 分类实测

`/home/user/voyage-jadx2/sources/defpackage/saq1.java`（`ToolCategory.LIFE`）共 29 项：

| 分类 | 项目 |
|---|---|
| 本轮落地 | `period` 经期助手、`bmi` BMI 计算、`wooden_fish` 电子木鱼、`life_grid` 人生小格、`almanac` 今日黄历、`perpetual_calendar` 万年历、`kinship` 亲戚称谓、`hand_danmaku` 手持弹幕、`random_copy` 随机文案、`motion_sickness` 防晕车 |
| 旧版生活/效率清单补充 | `scoreboard` 计分板、`subscription_manager` 订阅管理、`stopwatch` 秒表（Voyage 1.1.4 新版归 PRODUCTIVITY/工具类，旧报告“生活与效率”列入；本轮按旧清单与用户“生活功能”语义补齐核心本地实现） |
| 替换为离线核心/部分覆盖 | `recipe_book` 菜谱大全（原 `HowToCookLibrary` 在线下载，本轮改为内置 374 条离线资产）、`dream` 周公解梦（原 `DreamRepository` 纯在线，本轮仅提供 26 条传统文化速查并在页面注明）、`fake_call` 模拟来电（原实现含系统级接听/通知能力，本轮为应用内全屏模拟弹窗与 ToneGenerator 提示音） |
| 未移植（在线/系统权限） | `apple_serial` 苹果序列号、`express` 快递查询、`gold_price` 金价、`oil_price` 油价、`price_compare` 全网比价、`house_watch` 二手房看板、`steps` 步数修改、`esports_news` 电竞资讯、`us_stock_daily` 美股日报、`hotboard` 今日热榜、`today_in_history` 历史上的今天、`daily_brief` 60 秒读懂世界、`railway` 铁路查询、`xianyu_heihua` 闲鱼黑话（已在生活百宝箱内置 27 条常用交易黑话词典，不代表完整上游词库） |

说明：`white_noise` 属 Voyage AUDIO_VIDEO、清风已有白噪音；`steam_sale`/`epic_free` 属 GAME，`df_market`/`movie_box_office` 属 GAME/STREAMING；待办、番茄钟、垃圾分类、八字、日历等清风已有，不重复新建页面。

### 2. Voyage 反编译核对

- 全量 jadx 反编译 22 个 dex 因环境内存受限失败；改为按单个 dex 反编译，`classes2.dex` 输出 `/home/user/voyage-jadx2`（含工具目录 `saq1.java`）。
- 生活核心类按 DEX 定义位置用 `jadx --single-class` 反编译到 `/home/user/voyage-core/`，成功读取：`PeriodRepository`、`PeriodDatabase`、`PeriodDao`、`BmiRepository`、`DreamRepository`、`DanmakuRepository`、`LifeGridRepository`、`HowToCookLibrary`、`RecipeRepository`、`StopwatchRepository`、`ScoreboardRepository`、`TodayInHistoryRepository`、`WoodfishRepository`、`AlmanacRepository`、`AppleSerialRepository`、`KinshipViewModel`、`Relation`、`Gender` 等。
- 关键事实：
  - `DreamRepository` 仅返回网络接口 code 200/250/260，APK 内无离线解梦词库；`TodayInHistoryRepository` 依赖 `sources.json` 与日期 JSON 网络缓存；`HowToCookLibrary` 从 GitHub raw/jsDelivr 拉取 HowToCook，本轮已改为 assets 内置。
  - `KinshipViewModel` 仅使用 10 种 `Relation` 枚举（FATHER/MOTHER/ELDER_BROTHER/YOUNGER_BROTHER/ELDER_SISTER/YOUNGER_SISTER/HUSBAND/WIFE/SON/DAUGHTER），称谓算法在混淆类中；本轮在 `KinshipScreen.kt` 实现显式关系链查表 + 兜底可读关系串，覆盖常用堂表/侄甥/孙辈/姻亲称谓，并在页面标注为简化普通话称谓。
  - 原木鱼/计分/订阅/秒表基于 Room + DataStore + WorkManager + 通知/小部件；本轮用 SharedPreferences + JSON 保留核心记录与计算，不承诺后台通知或桌面小部件能力。

## 二、交付清单

### 1. 代码（14 个文件，2,210 行）

| 文件 | 作用 |
|---|---|
| `life/LifeCommon.kt` | SharedPreferences `qf_life_voyage`、JSON 工具、日期工具、`LifePage` / `LifeCard` / `LifeChip` / `LifeRow` / `LifeKeyValue` |
| `life/LifeVoyageScreen.kt` | 13 个 `toolId` 统一调度，未知 id 显示占位错误页 |
| `life/PeriodScreen.kt` | 经期记录、周期预测、易孕窗口、症状标签、历史管理 |
| `life/BmiScreen.kt` | BMI、三套标准、健康体重、体脂率、BMR、历史 |
| `life/WoodfishScreen.kt` | 木鱼敲击计数、目标、音效/触感、7 日统计 |
| `life/LifeGridScreen.kt` | 人生周格子 Canvas、进度统计、重要日子倒数 |
| `life/AlmanacScreen.kt` | 今日黄历与万年历（lunar 1.7.9） |
| `life/KinshipScreen.kt` | 关系链称谓推算 + 43 条称谓词典搜索 |
| `life/DanmakuScreen.kt` | 全屏滚动手持弹幕与设置 |
| `life/ScoreboardScreen.kt` | 双队计分、步长、计时、历史 |
| `life/SubscriptionScreen.kt` | 订阅周期、月均/年度支出、续费顺延 |
| `life/StopwatchScreen.kt` | 高精度秒表、计次、历史 |
| `life/RecipeScreen.kt` | 离线菜谱搜索、分类、原料与步骤展开 |
| `life/LifeExtrasScreen.kt` | 油费油耗、随机文案、闲鱼黑话、周公解梦、模拟来电、防晕车 |

### 2. 离线数据与许可

- `app/src/main/assets/life/howtocook_recipes.json`：374 条、476,292 字节、10 个分类（荤菜 111、素菜 65、主食 59、水产 28、早餐 25、汤羹 24、饮品 23、甜品 19、半成品 10、调料 10），SHA-256 `41e61cb8c226dc38403b060ec7e32b818ae511947677dfef134b450754036a25`。
- 清洗：剔除模板菜谱 `示例菜`，正则移除 `<!-- ... -->`、反引号、`*` 加粗符号并压缩空白；字段 `title/category/desc/difficulty/calories/ingredients/steps`。
- 许可：`licenses/HOWTOCOOK_UNLICENSE.txt` 与 `app/src/main/assets/licenses/HOWTOCOOK_UNLICENSE.txt`（Unlicense 全文，1211 字节）。

### 3. 路由与入口

- `ui/QfRoutes.kt`：新增 `LIFE_VOYAGE_PREFIX`、13 个 `LIFE_VOYAGE_*` 常量、`LIFE_VOYAGE_TOOL_IDS`。
- `ui/MainScreen.kt`：新增 13 个 `composable(...)` 目的地。
- `MainActivity.kt`：`sanitizeRoute()` 允许外部 `ROUTE` extra 传入 `life_voyage/<合法 id>`。
- `ui/screens/ToolsScreen.kt`：新增 13 个生活工具条目，工具中心 102 → 115；全局搜索、首页网格、索引、收藏、快捷入口通过既有 `toolItems` 自动获得入口。
- `ui/screens/OpenSourceScreen.kt`、`core/AppVersion.kt`、`THIRD_PARTY_NOTICES.md`、`README.md` 同步 R78 内容。

## 三、静态核对结果

1. **词法/括号**：脚本去除字符串与注释后检查 14 个新文件括号配对，全部通过。
2. **路由一致性**：脚本核对 13 个常量在 `QfRoutes`、`MainScreen`、`ToolsScreen`、`LifeVoyageScreen` 四处一致；`ToolItem` 计数 115、其中 R78 条目 13。
3. **资产解析**：Python 解析 `howtocook_recipes.json` 成功，374 条、10 分类，字段齐全；页面读取使用 `assets.open("life/howtocook_recipes.json")`。
4. **lunar API**：从 `/home/user/lunar-1.7.9.jar` class 常量池核对 `Solar.fromYmd` / `getLunar`、`Lunar.getDayYi/getDayJi/getDayJiShen/getDayXiongSha/getDayTianShen*/getZhiXing/getDayChongDesc/getDaySha/getDayNaYin/getXiu/getXiuLuck/getFestivals/getOtherFestivals/getYearInGanZhi/getMonthInGanZhi/getDayInGanZhi/getYearShengXiao`、`LunarTime.fromYmdHms/getTianShenLuck/getGanZhi/getYi/getJi` 均存在；`cn.6tail:lunar:1.7.9` 已在 `app/build.gradle.kts` 依赖中，无需新增依赖。
5. **静态修复**：检查期间修复 `BmiScreen` 三处 `LifeChip` 尾随 lambda 实际绑定到 `modifier` 的调用错误，改为显式 `onClick = {...}`；将 `SubscriptionScreen` 局部 `items` 列表重命名为 `subs`；修正 `StopwatchScreen` LazyColumn 内 `fillMaxSize` 为 `fillMaxWidth`；补齐 `KinshipScreen` 的 `fillMaxWidth` 导入；弹幕宽度初始化补 `onSizeChanged` 起点。
6. **未做**：未运行 Gradle 编译/单测/打包；未启动模拟器或真机；未生成 layoutlib 截图。Compose 实际签名解析（尤其 Material3 1.5.0-alpha18、Compose Runtime 新状态 API）、运行期布局与性能仍需授权编译后验证。

## 四、风险与后续建议

- **编译风险**：新页面大量使用 Material3 组件、`FlowRow`、`produceState`、`withFrameNanos`、`ToneGenerator`；虽已手工核对参数与导入，仍需首次编译确认。建议获得授权后先执行一次 `:app:compileDebugKotlin`，优先处理导入/API 版本差异。
- **功能边界**：在线行情、快递、铁路、热榜、比价、房价、美股、电竞、步数与“历史上的今天”未移植；若后续需要，可按既有网络层逐项接入，但应在 UI 中明确来源、缓存与失败态，不伪造数据。
- **数据正确性**：经期预测、BMI 体脂/BMR 与健康体重均为通用估算，页面已注明不替代医生诊断；黄历/解梦/黑话为传统文化或经验整理，仅作生活参考。
- **系统集成**：订阅通知、木鱼/秒表桌面小部件、系统来电界面均未实现；如需与原 Voyage 对齐，下一步可接 WorkManager 提醒、Room 迁移与小组件。
- **真机专项**：弹幕逐帧滚动性能、人生小格 Canvas 在 85 行 × 52 列下的绘制性能、秒表/计分板前后台切换后的计时连续性、模拟来电 ToneGenerator 释放与音量行为，均需真机验证。

## 五、结论

R78 在**不编译、不打包**的约束下，完成了 Voyage 生活功能中 13 组可离线核心工具的源码、374 条离线菜谱、许可、四处路由接线与文档交付；工具中心由 102 增至 115。静态检查通过，但**不能据此宣称已编译可用或已真机验收**。