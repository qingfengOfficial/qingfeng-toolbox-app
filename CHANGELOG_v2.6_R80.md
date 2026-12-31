# 清风工具箱 v2.6 · R80 变更记录（Voyage 1.1.5 剩余生活在线功能）

日期：2026-12-24
版本：`versionName = "2.6"`、`versionCode = 26`（保持不变）
范围：按用户要求回到“继续移植 Voyage”主线，并从官方下载页 `https://link3.cc/chuanyi_voyage` 获取最新版 **Voyage 1.1.5**（通过公开 HTTP 接口/命令行下载，**未使用平台浏览器**）。在 R78 已移植 13 项离线生活功能、R79 已移植 3 项开源清单生活技能之后，本轮基于真实公开数据源落地剩余 LIFE 工具中的 6 项在线生活功能，并顺带修复 R79 工具列表漏逗号问题。

> 重要：按用户长期约束，**本轮未运行 Gradle / compile / test / assembleRelease / 打包 / 构建**，也未进行真机安装。以下为源码、资源、路由、许可与文档交付；静态核对与接口样例实测不能替代编译与真机验证。

## 一、Voyage 最新版下载与差异核对

- 官方入口：`https://link3.cc/chuanyi_voyage`；通过 Link3 公开资料接口 `POST https://link3.cc/api/no_auth/user`（`{"username":"chuanyi_voyage"}`）取得官方下载站 `https://download.tesrouter.com`，再经 AList 接口列目录/取直链下载，未使用平台浏览器。
- 下载文件：`voyage-release-1.1.5-arm64-v8a.apk`（位于会话目录 `/home/user/Doubao/chats/38458298403296514/`，非交付物），223,353,247 字节，SHA-256 `7ab71033e7fe1a43ea20410bffcfe0f441f07da144d7495a03ab32f7e8104c10`。
- 包信息实读：`versionName=1.1.5`、`versionCode=1010599`、包名 `com.cityray.aihrplus.vgjx`。
- 与 1.1.4 差异（apktool 资源对比 + 资产目录对比）：
  - 中文 `strings.xml` 新增 17 个 key、无删除：music 7 条（停用插件/收回悬浮球/展开播放控制/导出歌词等）、floating 5 条（小窗控制）、短剧上线提示 3 条、radio 2 条。
  - 资产顶级目录无新增，仅移除 1.1.4 的 5 个 `test_*.js/mjs` 测试文件。
  - 结合 1.1.4 的 `ToolCategory.LIFE` 29 项目录与 1.1.5 资源差异，判断 **1.1.5 主要是交互/短剧小更新，生活工具集合未变**（【推测】基于资源与资产差异，未见需新增 LIFE 页面的证据；未通过真机登录逐项核对）。

## 二、新增工具（工具中心 118 → 124）

| 工具 | 路由 / 调度 ID | 真实数据源 | 本地能力 |
|---|---|---|---|
| 每日简报 | `life_voyage/daily_brief` | 60s API `GET /v2/60s` | 今日要闻 15 条、日期/星期/农历、每日一句；支持复制简报、查看原文；按当天日期判断是否自动刷新，本地缓存原文 |
| 历史上的今天 | `life_voyage/today_in_history` | 60s API `GET /v2/today-in-history` | 按全部/事件/出生/逝世筛选；年份徽标、3 行折叠/展开全文、词条链接；复制当前筛选结果；当日缓存 |
| 今日热榜 | `life_voyage/hotboard` | 60s API `/v2/baidu/hot`、`/v2/weibo`、`/v2/zhihu`、`/v2/toutiao` | 百度/微博/知乎/头条四榜切换；排名、标题、摘要折叠、热度、来源链接；5 分钟缓存，打开/切换自动刷新并限频 |
| 金价行情 | `life_voyage/gold_price` | 60s API `GET /v2/gold-price` | 大盘/金属卡片（卖出价、今日、最高/最低、单位、更新时间）；品牌金店/银行金条/回收按返回展示，空数据如实提示不编造 |
| 今日油价 | `life_voyage/oil_price` | 60s API `GET /v2/fuel-price?region=` | 16 个省份切换（92#/95#/98#/0#）、下次调价窗口/方向/吨价与升价折算；按省缓存并记住上次省份，失败提示 522 可重试 |
| 铁路余票 | `life_voyage/railway` | 12306 官方站名表 + 公开余票接口 | 离线内置 3,423 站搜站（中文/拼音/简拼/城市）、选站确认；今天/明天/后天快捷日期；余票车次列表、席别与可预订标识；复制结果，保留上次查询 |

新增页面调度：`life/LifeVoyageScreen.kt` 按 `toolId` 分发到 `DailyBriefScreen` / `HistoryTodayScreen` / `HotBoardScreen` / `GoldPriceScreen` / `OilPriceScreen` / `RailwayScreen`。

## 三、新增与修改文件

### 新增 Kotlin（6 个文件，1,861 行）

| 文件 | 行数 | 作用 |
|---|---:|---|
| `life/LifeWeb.kt` | 93 | 60s API OkHttp GET、`{code,data,message}` 校验、异常消息提取、SharedPreferences 缓存与时间格式化 |
| `life/DailyBriefScreen.kt` | 204 | 每日简报页面；加载/错误/缓存、复制简报、跳转原文 |
| `life/HistoryTodayScreen.kt` | 265 | 历史上的今天页面；类型筛选、条目展开、复制与词条链接 |
| `life/HotBoardScreen.kt` | 276 | 今日热榜页面；四榜切换、热度格式化、5 分钟缓存与限频 |
| `life/MarketScreens.kt` | 469 | 金价行情页 + 今日油价页；动态字段兼容空数组、16 省切换、趋势卡 |
| `life/RailwayScreen.kt` | 554 | 离线站名表加载/匹配、12306 初始化+动态查询路径、CookieJar、回车次/席别解析、上次查询恢复与复制 |

### 新增资产与许可

| 文件 | 大小 / SHA-256 | 来源 |
|---|---|---|
| `app/src/main/assets/life/railway_stations.json` | 294,355 字节 / `78aa0e5128a6e1c31097f3279428c0bd3d0064545d3b1c43bcd2e4fe4d652cbf` | 12306 官方 `station_name.js` 解析生成，3,423 个去重电报码站名，字段 code/name/pinyin/initials/city |
| `licenses/60s-API-MIT.txt`、`app/src/main/assets/licenses/60S_API_MIT.txt` | 1,083 字节 / `787fca056b13c7f75e71cf490b18f450eda47448b03a73c8b93bb80af047d640` | 60s 上游 `license`（MIT，Copyright (c) 2022-Present Viki） |

### 接线修改

- `ui/QfRoutes.kt`：新增 6 个 `LIFE_VOYAGE_*` 路由常量，`LIFE_VOYAGE_TOOL_IDS` 13 → 19 项。
- `ui/MainScreen.kt`：新增 6 个 `composable(QfRoutes.LIFE_VOYAGE_*)`，调用 `LifeVoyageScreen("<id>", onBack = popBackStack)`。
- `MainActivity.kt`：现有 `isLifeVoyage` 按 `LIFE_VOYAGE_TOOL_IDS` 自动放行，无需额外分支。
- `ui/screens/ToolsScreen.kt`：新增 6 个 `ToolItem`（分类“生活”、badge“Voyage”、离线=false），**同时修复 R79 第 193 行“生活百宝箱”后缺少逗号导致的列表语法错误**（新增条目需插在该行之后，已补逗号）；工具中心条目 **118 → 124**，无重复路由。
- `core/AppVersion.kt`：新增 R80 公告并置顶（版本号仍 2.6 / versionCode 26）。
- `ui/screens/OpenSourceScreen.kt`：置顶 R80 数据源与参考版本说明。
- `README.md`、`THIRD_PARTY_NOTICES.md`（新增第四十一节）：同步本轮功能、数据源、许可证与范围边界。

## 四、数据获取与缓存策略

- 60s API（`https://60s.viki.moe`，MIT）：统一 `LifeWeb.fetch60sRaw()` GET，校验 `code==200` 且含 `data`；HTTP 非 2xx 时优先取 JSON `message`，否则报 `HTTP xxx`。
- 缓存：全部写入 `qf_life_voyage` SharedPreferences 的 `web_<key>` 与 `web_<key>_at`；不同工具 key 隔离：`daily_brief`、`history_today`、`hot_<board>`、`gold_price`、`oil_price_<省份>`、`railway_<日期>_<出发码>_<到达码>`。
- 限频与失败降级：简报按日期、历史按 `MM-dd` 自动刷新；热榜 5 分钟内不重复请求，手动刷新有 60 秒尝试间隔保护；金价/油价 10 分钟内不自动重复；任何失败保留上次缓存并在 UI 展示错误原因与重试按钮。
- 12306：`RailwayApi` 每次查询先清空内存 CookieJar → GET `otn/leftTicket/init?linktypeid=dc` → 正则读取 `CLeftTicketUrl`（默认 `leftTicket/queryG`）→ 带 Cookie/Referer/X-Requested-With 请求余票接口；解析 `data.result` 的分隔字符串与 `data.map` 站名；仅只读查询，不下单、不绕过验证码。

## 五、验证结果（静态/接口样例，未编译）

- 词法括号检查：6 个新文件 + `LifeVoyageScreen.kt`、`QfRoutes.kt`、`MainScreen.kt`、`ToolsScreen.kt` 全部通过（去除字符串/字符/注释后括号配平）。
- 接线一致性：`LIFE_VOYAGE_TOOL_IDS` 共 19 项，6 个新 id 在 `QfRoutes` 常量、`MainScreen`、`LifeVoyageScreen`、`ToolsScreen` 四处均存在；`ToolItem` 计数 124。
- 60s API 样例（curl 实测，2026-12-24）：`/v2/60s` 15 条 news、含 date/lunar/day_of_week/tip；`/v2/today-in-history` 14 条（出生 5/事件 5/逝世 4）；百度 50、微博 50、知乎 30、头条 50；`/v2/gold-price` metals 9 条、stores/banks/recycle 为空；`/v2/fuel-price?region=北京` items 4 条并含 trend。
- 12306 实测（2026-12-24，北京南 VNP → 上海虹桥 AOH，2026-12-25）：init 取得 `leftTicket/queryG`，余票接口 HTTP 200，`status=true`，`result=55` 条；首条 G531 06:08–12:04 历时 05:56，商务座 5 张、二等/一等为“无”。站名表可解析 北京南=VNP、上海虹桥=AOH、赣州西=GOG。

## 六、未纳入本轮的 LIFE 工具（如实说明）

| 工具 | 状态与原因 |
|---|---|
| `apple_serial` | 需调用 Apple 官方保修/序列号查询并处理验证；未找到无需密钥的稳定公开接口 |
| `express` | 快递查询通常需商业接口 key/签名或平台授权；未验证到可长期无密钥使用的公开接口 |
| `price_compare` | 电商比价依赖各平台商品数据/反爬与授权，无法在无授权条件下稳定直连 |
| `house_watch` | 房产监控依赖房源平台数据与后台提醒，缺少可验证的公开无鉴权数据源 |
| `steps` | 依赖设备计步传感器/健康权限与真机测试，不适合在未编译、未真机条件下声称落地 |
| `esports_news` | 未找到稳定公开、授权清晰的电竞资讯接口 |
| `us_stock_daily` | 美股日线需可靠行情源/密钥与数据授权，未验证到可无鉴权直连的稳定接口 |
| `xianyu_heihua` | 完整词库检索到多为规避平台规则/敏感黑话内容，未找到可安全完整移植的开源词库；R78 仅保留 27 条通用词条，不扩展 |

## 七、许可与来源

- 新增/更新：`licenses/60s-API-MIT.txt`、`app/src/main/assets/licenses/60S_API_MIT.txt`、`THIRD_PARTY_NOTICES.md` 第四十一节、`OpenSourceScreen.kt` R80 分组。
- 未新增 Gradle/Maven 依赖；网络层复用工程已有 OkHttp 4.12.0 与 org.json。
- 内容版权归原来源站点所有，页面保留来源说明与原文/来源链接；行情与余票仅作参考，不构成投资建议或出行承诺。

## 八、验证边界与风险

- **未运行 Gradle 编译/单测/打包**，未真机安装验收；Kotlin 类型检查、Compose 编译与 Android 资源打包需后续授权后执行。
- 12306 与 60s API 为外部公开接口，可能限流、维护、改字段或触发风控；代码已做错误提示、缓存与动态路径，但不能保证长期不变。
- 60s API 高频访问会出现 429/1015 限流，部分省份油价偶发 522；已采用缓存与手动重试，不自动轮询。
- `gold-price` 的 stores/banks/recycle 当前样例为空，页面已如实提示，不伪造品牌报价。
- Voyage 1.1.5 的生活工具集合未变属于基于资源/资产差异的推断，尚未在真机逐项核对。