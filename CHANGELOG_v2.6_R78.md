# 清风工具箱 v2.6 · R78 变更记录（Voyage 生活功能离线移植）

日期：2026-12-24
版本：`versionName = "2.6"`、`versionCode = 26`（保持不变）
范围：按 Voyage 1.1.4 `ToolCategory.LIFE` 清单与旧版“生活与效率”资料，在清风既有 Kotlin/Compose 架构内重新实现可离线运行的生活工具核心，不伪造在线服务结果。

> 重要：按用户既有约束，**本轮未运行 Gradle / compile / assembleRelease / 打包 / 构建**，以下为源码、离线资产、路由、许可与文档交付；静态核对不能替代编译与真机验证。

## 一、新增工具（工具中心 102 → 115）

| 工具 | 路由 / 调度 ID | 代码 | 本地能力 |
|---|---|---|---|
| 经期助手 | `life_voyage/period` | `life/PeriodScreen.kt` | 经期开始日记录、最近 6 次有效周期（18–60 天）均值预测、下次经期与易孕窗口、今日症状标签、历史删除；SharedPreferences `period_starts` / `period_symptoms` |
| BMI 计算 | `life_voyage/bmi` | `life/BmiScreen.kt` | 身高/体重/年龄/性别；中国、WHO、亚太三套判定；健康体重范围、Deurenberg 体脂估算、Mifflin-St Jeor BMR；最近 30 条历史 |
| 电子木鱼 | `life_voyage/woodfish` | `life/WoodfishScreen.kt` | 圆形木鱼点击计数、ToneGenerator 音效与 HapticFeedback 触感、每日目标调整、本地总功德与最近 7 天条形统计 |
| 人生小格 | `life_voyage/lifegrid` | `life/LifeGridScreen.kt` | 出生日期 + 预期寿命（40–120 岁），Canvas 按周绘制 52 列人生格子、天数/周数/年龄与百分比、重要日子倒数与增删 |
| 今日黄历 | `life_voyage/almanac` | `life/AlmanacScreen.kt` | 复用 `lunar 1.7.9`：公历日期前后切换、农历年月日与生肖、干支、值神/建除、星宿/纳音、冲煞、吉神凶煞、宜忌、十二时辰吉凶与宜忌摘要 |
| 万年历 | `life_voyage/perpetual` | `life/AlmanacScreen.kt` | 公历月视图（周一起始、上月/下月）、每格显示农历日/月、节假日与日期详情（干支/纳音/星宿/值神/冲煞/宜忌） |
| 亲戚称谓 | `life_voyage/kinship` | `life/KinshipScreen.kt` | 从“我”出发选择爸爸/妈妈/配偶/兄弟姐妹/子女关系链推算常用称谓（含堂表、侄甥、孙辈、姻亲），本机保存链路；43 条常见称谓词典搜索 |
| 手持弹幕 | `life_voyage/danmaku` | `life/DanmakuScreen.kt` | 黑底全屏横向滚动字幕（`withFrameNanos` 逐帧位移）、文案/速度/字号/6 色可调，设置本地保存，支持重新开始 |
| 计分板 | `life_voyage/scoreboard` | `life/ScoreboardScreen.kt` | 双队名称与比分、步长 1/2/3/5/10、对局计时（帧时钟）、记录本局并清零、最近 20 条历史；状态与历史持久化 |
| 订阅管理 | `life_voyage/subscription` | `life/SubscriptionScreen.kt` | 月/季/年/周四周期、月均与年度支出估算、下次扣费日期与剩余天数、标记已续费自动顺延、删除；全部数据本机保存 |
| 秒表 | `life_voyage/stopwatch` | `life/StopwatchScreen.kt` | `SystemClock.elapsedRealtime` 高精度计时、暂停/继续、计次分段、复位、保存并复位、最近 15 条历史 |
| 菜谱大全 | `life_voyage/recipe` | `life/RecipeScreen.kt` | 离线读取 `assets/life/howtocook_recipes.json`（HowToCook 374 道），分类横滑筛选、按菜名/食材搜索、展开原料与步骤 |
| 生活百宝箱 | `life_voyage/extras` | `life/LifeExtrasScreen.kt` | 6 个本地子页：油费估算与百公里油耗反算；30 条随机文案与复制；27 条闲鱼黑话词典；26 条周公解梦（传统文化）；模拟来电倒计时/来电界面/提示音/接听计时；防晕车跟焦动画与 6 条贴士 |

公共层：`life/LifeCommon.kt` 提供 SharedPreferences `qf_life_voyage`、JSON 读写、日期工具、`LifePage` / `LifeCard` / `LifeChip` / `LifeRow` / `LifeKeyValue`；`life/LifeVoyageScreen.kt` 统一按 `toolId` 调度 13 个页面。

## 二、离线菜谱资产

- 来源：`Anduin2017/HowToCook`（https://github.com/Anduin2017/HowToCook ，Unlicense / Public Domain）。
- 解析上游 `dishes/**/*.md` 为紧凑 JSON，字段 `title / category / desc / difficulty / calories / ingredients / steps`；剔除模板菜谱并清理 HTML 注释、反引号与 Markdown 星号。
- 文件：`app/src/main/assets/life/howtocook_recipes.json`，**374 条、476,292 字节、10 个分类**，SHA-256：`41e61cb8c226dc38403b060ec7e32b818ae511947677dfef134b450754036a25`。
- 许可副本：`licenses/HOWTOCOOK_UNLICENSE.txt`、`app/src/main/assets/licenses/HOWTOCOOK_UNLICENSE.txt`。

## 三、接线与一致性

- `ui/QfRoutes.kt`：新增 `LIFE_VOYAGE_PREFIX`、13 个 `LIFE_VOYAGE_*` 路由常量与 `LIFE_VOYAGE_TOOL_IDS` 白名单集合。
- `ui/MainScreen.kt`：新增 13 个 `composable(QfRoutes.LIFE_VOYAGE_*)` 目的地，均调用 `LifeVoyageScreen(toolId, onBack = popBackStack)`。
- `MainActivity.kt`：`sanitizeRoute()` 对外部 `ROUTE` extra 放行 `life_voyage/<合法 id>`；未扩大任意路由访问面。
- `ui/screens/ToolsScreen.kt`：新增 13 个 `ToolItem`（分类“生活”，badge“Voyage”，offline=true），工具中心条目 **102 → 115**；未设置 `hiddenInGrid`，首页网格、工具中心、全局搜索、索引、收藏、快捷入口会按既有 `toolItems` 机制自动纳入。
- `ui/screens/OpenSourceScreen.kt` 新增 R78 分组；`core/AppVersion.kt` 顶部新增 R78 公告；`THIRD_PARTY_NOTICES.md` 新增第三十九节；`README.md` 顶部切换为 R78 摘要并链接本文件。

## 四、未移植 / 边界说明

Voyage 1.1.4 的 `ToolCategory.LIFE` 共 29 项，本轮只落地可离线、可真实本地计算的 13 组界面；以下**未移植**，未伪造结果：

- 依赖在线接口或实时数据：苹果序列号查询（`apple_serial`）、快递查询（`express`）、金价（`gold_price`，工程已有类似行情连接器但未新建页面）、油价（`oil_price`）、全网比价（`price_compare`）、二手房看板（`house_watch`）、电竞资讯（`esports_news`）、美股日报（`us_stock_daily`）、今日热榜（`hotboard`）、60 秒读懂世界（`daily_brief`）、铁路查询（`railway`）。
- 依赖系统健康数据/修改步数（`steps`，涉及权限且不应伪造步数）、需要完整历史事件数据集的“历史上的今天”（`today_in_history`，Voyage 原实现亦依赖网络缓存）。
- 周公解梦：Voyage 原 `DreamRepository` 为在线接口，无内置词库；本轮在“生活百宝箱”提供 26 条常见梦象的传统文化速查，并明确标注非科学解释，不等同于完整在线解梦库。
- 已有或部分覆盖的清单：待办、番茄钟、白噪音、垃圾分类、八字、日历等清风已有工具，不重复造页；Voyage 的计分板/秒表/订阅管理虽然在新版分类归 PRODUCTIVITY/工具类，但属于旧版“生活与效率”清单，本轮一并补齐核心本地实现。
- 原 Voyage 使用 Room / DataStore / WorkManager 通知 / 桌面小组件 / 广播接听等系统集成；本轮用 SharedPreferences + JSON 实现核心数据，未接通知、桌面小部件与系统级来电广播，模拟来电仅在本应用内全屏弹窗展示。

## 五、静态核对记录

- 14 个 `life/*.kt` 文件共 2,210 行，括号/花括号/方括号配对检查通过。
- 13 个路由常量在 `QfRoutes` / `MainScreen` / `ToolsScreen` / `LifeVoyageScreen` 四处的映射核对通过；`ToolItem` 计数 115，其中 R78 生活条目 13。
- 离线菜谱 JSON 解析成功：374 条、10 分类，字段齐全；HowToCook 许可文件在两处许可目录存在。
- lunar 1.7.9 方法名从 jar class 常量池核对：`Solar.fromYmd().getLunar()`、`Lunar.getDayYi/getDayJi/getZhiXing/getDayTianShenType/getDayChongDesc/getDaySha/getDayNaYin/getXiu/getFestivals` 等与调用一致；`LunarTime.fromYmdHms().getTianShenLuck/getGanZhi/getYi/getJi` 存在。
- 修复静态核对发现的 `LifeChip` 尾随 lambda 绑定到 `modifier` 的调用错误（改为 `onClick = {...}`）、局部 `items` 变量遮蔽、LazyColumn 内 `fillMaxSize` 等风险。
- **未做**：未运行 Gradle 编译/测试/打包，未真机运行，未做 layoutlib 截图；因此 Compose API 实际解析、运行期布局/性能与交互手感仍需用户授权编译后验证。