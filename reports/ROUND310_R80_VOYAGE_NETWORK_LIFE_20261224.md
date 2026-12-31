# ROUND310 · R80 Voyage 1.1.5 剩余生活在线功能移植报告

日期：2026-12-24
工程：`/home/user/Doubao/chats/38458298403296514/src`
版本：清风工具箱 v2.6（`versionCode 26`，未变更）
参考：官方最新 `voyage-release-1.1.5-arm64-v8a.apk` + Voyage 1.1.4 `ToolCategory.LIFE` 29 项工具目录

> 合规声明：按用户长期约束，**本轮未运行任何 Gradle 任务（sync / compile / test / assemble / package / build）**，未安装真机，也**未使用平台浏览器**（下载与接口验证均使用命令行 HTTP/curl）。所有结论来自源码静态核对、真实接口样例与资产解析，**不能替代编译与真机验证**。

## 一、目标与范围

用户在前两轮澄清后要求回到 Voyage 主线：“还有我说 voyages 继续移植，上面说的是叫你先干 github 移植，还有下载 voyages 最新版”，并提供官方下载页 `https://link3.cc/chuanyi_voyage`，随后明确“不要使用平台浏览器”。

本轮目标：
1. 从官方渠道确认并下载最新版 Voyage，记录版本与差异。
2. 在 R78（13 项离线生活工具）与 R79（3 项 GitHub 开源清单生活技能）之后，继续补齐 Voyage `ToolCategory.LIFE` 中剩余、且能通过真实公开数据源可靠实现的生活工具。
3. 修复 R79 工具列表缺少逗号问题；同步路由、工具中心、公告、许可、文档与长程状态。
4. 不新增 Gradle/Maven 依赖，不运行编译/打包，不编造在线数据。

### 本轮落地 6 项

| 工具 | 路由 | 数据源 |
|---|---|---|
| 每日简报 `daily_brief` | `life_voyage/daily_brief` | 60s API `/v2/60s` |
| 历史上的今天 `today_in_history` | `life_voyage/today_in_history` | 60s API `/v2/today-in-history` |
| 今日热榜 `hotboard` | `life_voyage/hotboard` | 60s API `/v2/baidu/hot`、`/v2/weibo`、`/v2/zhihu`、`/v2/toutiao` |
| 金价行情 `gold_price` | `life_voyage/gold_price` | 60s API `/v2/gold-price` |
| 今日油价 `oil_price` | `life_voyage/oil_price` | 60s API `/v2/fuel-price?region=` |
| 铁路余票 `railway` | `life_voyage/railway` | 12306 官方 `station_name.js` 站名表 + 官方公开余票查询接口 |

### 未纳入本轮的 8 项（Voyage LIFE 目录剩余）

| 工具 | 结论与原因 |
|---|---|
| `apple_serial` | 需要 Apple 官方保修/序列号查询并处理校验；未找到可验证的无密钥稳定公开接口，不编造接口 |
| `express` | 快递查询需要商业 API key/签名或平台授权；未验证到可长期无密钥使用的公开接口 |
| `price_compare` | 电商比价需要平台商品数据/授权，抓取受反爬与条款限制 |
| `house_watch` | 房源监控依赖平台数据与持续提醒，缺少可验证公开无鉴权源 |
| `steps` | 依赖设备计步传感器、健康权限与真机验证；未编译条件下不应声称已落地 |
| `esports_news` | 未验证到稳定公开、授权清晰的电竞资讯接口 |
| `us_stock_daily` | 美股日线需可靠行情源/密钥与数据授权，无已验证无鉴权直连方案 |
| `xianyu_heihua` | 检索到的完整词库多为规避平台规则/敏感黑话内容，未找到可安全完整移植的开源词库；维持 R78 的 27 条通用词条，不扩展 |

说明：R78 已有“生活百宝箱 → 油费油耗”计算器；本轮油价页负责各省零售价与调价趋势，两者互补，页面已注明入口。

## 二、Voyage 1.1.5 官方下载与差异核对

### 1. 下载路径（不使用平台浏览器）

- 官方页面 `https://link3.cc/chuanyi_voyage` 为前端渲染页面，`web_fetch` 仅得到空壳。
- 通过页面脚本找到 Link3 公开资料接口：`POST https://link3.cc/api/no_auth/user`，请求体 `{"username":"chuanyi_voyage"}`，返回官方下载链接（其旧直链 `voyage-release-1.0.17-alpha.01-arm64-v8a.APK` 实际指向 AList 下载站 `https://download.tesrouter.com` 的页面）。
- 调 AList 公开接口 `POST https://download.tesrouter.com/api/fs/list`（`path=/Android`，`per_page=100`）列出可用 APK：
  - `voyage-release-1.1.4-arm64-v8a.apk`：225,243,346 字节，2026-12-14；
  - `voyage-release-1.1.5-arm64-v8a.apk`：223,353,247 字节，2026-12-18。
- 经 `POST https://download.tesrouter.com/api/fs/get`（`path=/Android/voyage-release-1.1.5-arm64-v8a.apk`）取直链下载到 `/home/user/Doubao/chats/38458298403296514/voyage-release-1.1.5-arm64-v8a.apk`。

### 2. 文件校验

| 项目 | 值 |
|---|---|
| 文件名 | `voyage-release-1.1.5-arm64-v8a.apk` |
| 大小 | 223,353,247 字节 |
| SHA-256 | `7ab71033e7fe1a43ea20410bffcfe0f441f07da144d7495a03ab32f7e8104c10` |
| versionName | `1.1.5` |
| versionCode | `1010599` |
| package | `com.cityray.aihrplus.vgjx` |
| 解包工作目录 | `/home/user/voyage-1.1.5-apktool`（非交付物） |

### 3. 1.1.4 → 1.1.5 差异（事实）

- 使用 apktool `-s` 分别解包 1.1.4 与 1.1.5，对比 `res/values-b+zh+Hans/strings.xml`：1.1.5 新增 **17** 个 key、删除 **0** 个。
  - music 7 条：如“已停用插件”“收回悬浮球”“展开播放控制”“导出歌词”等；
  - floating 5 条：“放大小窗”“隐藏控制”“恢复默认大小”“显示控制”等；
  - short（短剧）3 条上线提示；
  - radio 2 条。
- 对比 `assets/` 顶级目录：无新增资产目录；仅 1.1.4 的 5 个 `test_*.js/mjs` 测试文件在 1.1.5 中不存在。
- 1.1.4 反编译 `defpackage/saq1.java` 显示 `ToolCategory.LIFE` 共 29 项；1.1.5 资源差异中未见新增 LIFE 工具字符串或资产。

### 4. 差异结论与不确定性

【事实】1.1.5 相对 1.1.4 是字符串/资源级别的小版本更新，主要是音乐/悬浮小窗/短剧/电台交互提示。
【推测】生活工具集合没有变化，因此沿用 1.1.4 的 29 项 LIFE 目录规划剩余工具是合理的。
【局限】未在真机登录逐项核对 1.1.5 全部入口，也未深挖 1.1.5 dex 中每个工具 ID 的字符串混淆情况；若后续发现新增生活工具，以实际反编译/真机为准。

## 三、真实数据源验证

### 1. 60s API（MIT，Vikiboss/60s）

- 根地址 `https://60s.viki.moe`，文档 `https://docs.60s.viki.moe/`，仓库 `https://github.com/vikiboss/60s`，许可原文抓取自 `https://raw.githubusercontent.com/vikiboss/60s/main/license`（MIT，Copyright (c) 2022-Present Viki `<hi@viki.moe>`）。
- 2026-12-24 通过 curl 实测样例（保存于 `/home/user/60s_samples/`）：

| 端点 | 实测结果 | 字段要点 |
|---|---|---|
| `/v2/60s` | `code=200`，`news` 15 条 | `date`、`news[]`、`tip`、`day_of_week`、`lunar_date`、`link`、`api_updated`、`updated` |
| `/v2/today-in-history` | `items` 14 条：出生 5、事件 5、逝世 4 | `date`（MM-dd）、`items[{title,year,description,event_type,link}]` |
| `/v2/baidu/hot` | 50 条 | `rank`、`title`、`desc`、`score_desc`/`score`、`url` |
| `/v2/weibo` | 50 条 | `title`、`hot_value`、`link` |
| `/v2/zhihu` | 30 条 | `title`、`detail`、`hot_value_desc`、`link` |
| `/v2/toutiao` | 50 条 | `title`、`hot_value`、`link` |
| `/v2/gold-price` | `metals` 9 条；`stores`/`banks`/`recycle` 均为 0 条 | `date`、`metals[{name,sell_price,today_price,high_price,low_price,unit,updated}]` |
| `/v2/fuel-price?region=北京` | `items` 4 条（92#/95#/98#/0#）；`trend` 有值 | `region`、`trend{next_adjustment_date,direction,change_ton_desc,change_liter_desc,description}`、`items[{name,price_desc}]`、`link`、`updated` |

- 已知限制：快速连发会触发 Cloudflare 1015/429 限流；部分省份油价曾出现上游 500/522。因此页面全部做缓存、限频与错误提示，不自动轮询；`gold-price` 三类报价为空时如实显示“数据源当前未返回”，不编造。

### 2. 中国铁路 12306

- 站名资产：抓取官方 `https://kyfw.12306.cn/otn/resources/js/framework/station_name.js`，解析 `@` 分隔记录、按电报码去重，生成 `app/src/main/assets/life/railway_stations.json`：3,423 站，294,355 字节，SHA-256 `78aa0e5128a6e1c31097f3279428c0bd3d0064545d3b1c43bcd2e4fe4d652cbf`。
- 解析核对：北京南=`VNP`，上海虹桥=`AOH`，赣州西=`GOG`，北京=`BJP`，上海=`SHH`。
- 2026-12-24 实测查询流程（命令行模拟源码逻辑）：
  1. GET `https://kyfw.12306.cn/otn/leftTicket/init?linktypeid=dc`（保存 Cookie）得到 `CLeftTicketUrl = 'leftTicket/queryG'`；
  2. GET `https://kyfw.12306.cn/otn/leftTicket/queryG?leftTicketDTO.train_date=2026-12-25&leftTicketDTO.from_station=VNP&leftTicketDTO.to_station=AOH&purpose_codes=ADULT`（带 Cookie、Referer、X-Requested-With），HTTP 200，42,272 字节；
  3. JSON `status=true`，`data.result` 55 条；首条 `G531 06:08–12:04 历时 05:56`，商务座 `5`、二等座/一等座为 `无`。
- 字段索引对齐（样例 59 个 `|` 字段）：3 车次、6/7 出发/到达站码、8 发车、9 到达、10 历时、11 可预订 `Y`、21 高级软卧、23 软卧、24 软座、26 无座、28 硬卧、29 硬座、30 二等座、31 一等座、32 商务座、33 特等座；`data.map` 为站码→站名。
- 合规边界：只做余票查询，不下单、不绕过验证码；接口变更/风控时提示用户稍后重试。

## 四、源码实现

### 新增 6 个 Kotlin 文件（1,861 行）

| 文件 | 行数 | 关键实现 |
|---|---:|---|
| `life/LifeWeb.kt` | 93 | OkHttp 单例（12s 连接/20s 读取/28s 总超时）；`getText()` 非 2xx 优先解析 JSON `message`；`fetch60sRaw()` 校验 `code==200` 且含 `data`；SharedPreferences `web_<key>`/`web_<key>_at` 缓存；时间/相对时间格式化 |
| `life/DailyBriefScreen.kt` | 204 | 读取缓存并比较缓存日期是否等于今天，过期自动刷新；展示日期/星期/农历、15 条要闻、每日一句、数据源更新时间；复制纯文本简报；`Intent.ACTION_VIEW` 打开原文；错误卡与重试 |
| `life/HistoryTodayScreen.kt` | 265 | 对比缓存 `date` 与当前 `MM-dd` 决定自动刷新；4 个筛选 chip（全部/事件/出生/逝世）；条目卡片点击展开/收起 3 行摘要；展开后显示词条按钮；复制当前筛选结果 |
| `life/HotBoardScreen.kt` | 276 | 4 个榜单 tab 各自独立缓存 key；`hotValueText()` 兼容 `hot_value_desc`/`score_desc`/数值万位格式化；`detail`/`desc` 统一；5 分钟缓存、60 秒尝试间隔保护、`loadingSlug` 防串榜；来源跳转 |
| `life/MarketScreens.kt` | 469 | 金价动态字段：`metals` 专项卡片 + `stores/banks/recycle` 通用报价行（识别 `*price*`/`recycle` 字段，带单位）；空数组如实提示。油价：16 省 chip、URL 编码、`oil_selected_region` 记忆、按省缓存、趋势与 4 档油价、来源链接 |
| `life/RailwayScreen.kt` | 554 | `loadStationAsset()` 从 assets 解析 3,423 站（IO 线程）；`stationMatches` 支持中文/拼音/简拼/城市；`resolveStation` 支持站名/拼音并去掉“站”后缀；日期校验今天..+14 天；`RailwayApi` 内存 CookieJar + init 读动态路径 + 只读 GET；`parse12306Trains()` 解析车次/席别；上次查询恢复与写入；复制余票文本 |

### 状态与并发处理

- 所有网络请求在 `withContext(Dispatchers.IO)` 或 `LifeWeb` 内部 `withContext(Dispatchers.IO)` 执行，Compose 主线程只更新状态。
- 每页通过 `loading`/`loadingSlug` 防止重复请求；成功才覆盖缓存与页面数据，失败保留上次内容并显示错误信息。
- 60s API 单客户端复用 OkHttp 连接池；未引入任何新依赖。

## 五、接线与静态核对

### 1. 四处接线

- `ui/QfRoutes.kt`：新增 `LIFE_VOYAGE_DAILY_BRIEF`、`LIFE_VOYAGE_TODAY_IN_HISTORY`、`LIFE_VOYAGE_HOTBOARD`、`LIFE_VOYAGE_GOLD_PRICE`、`LIFE_VOYAGE_OIL_PRICE`、`LIFE_VOYAGE_RAILWAY` 6 个常量；`LIFE_VOYAGE_TOOL_IDS` 从 13 项扩至 19 项（`daily_brief`、`today_in_history`、`hotboard`、`gold_price`、`oil_price`、`railway`）。
- `ui/MainScreen.kt`：新增 6 个 `composable(QfRoutes.LIFE_VOYAGE_*)` 调用 `LifeVoyageScreen("<id>", onBack = popBackStack)`。
- `MainActivity.kt`：`isLifeVoyage` 已按 `LIFE_VOYAGE_TOOL_IDS` 放行，静态核对确认无需改动白名单。
- `ui/screens/ToolsScreen.kt`：新增 6 个 `ToolItem`（分类“生活”、badge“Voyage”、离线=false，图标 `Newspaper`/`History`/`Whatshot`/`Paid`/`LocalGasStation`/`Train`）；**修复第 193 行“生活百宝箱”后缺少逗号**；计数 **118 → 124**。

### 2. 静态检查脚本结果

- 词法括号检查：新 6 文件 + `LifeVoyageScreen.kt`、`QfRoutes.kt`、`MainScreen.kt`、`ToolsScreen.kt` 全部返回 `OK`（去字符串/字符/注释后配平 `()[]{}`）。
- 路由核对：6 个 id 在 `QfRoutes` 常量、`MainScreen`、`LifeVoyageScreen`、`ToolsScreen` 均为 `True`；`LIFE_VOYAGE_TOOL_IDS` 长度 19；`ToolItem` 计数 124。
- 资产核对：`railway_stations.json` 大小/SHA-256 与文档一致；`60s-API-MIT.txt` 两份副本哈希一致。

> 静态检查不能发现 Kotlin 类型错误、Compose API 签名或资源打包问题；**需获得授权后运行 Gradle 编译验证**。

## 六、文档、许可与公告更新

- 新增 `CHANGELOG_v2.6_R80.md`、本报告 `ROUND310_R80_VOYAGE_NETWORK_LIFE_20261224.md`。
- `README.md`：标题改为 R80 持续增强，新增 R80 摘要条目与详细变更链接。
- `AppVersion.kt`：新增 `ANNOUNCEMENT_BODY_2026_12_24_R80` 并置顶 `ANNOUNCEMENTS`（id `v2_6_life_voyage_network_r80_2026_12_24`），版本号仍 2.6/26。
- `OpenSourceScreen.kt`：置顶 R80 分组，列出 60s API（MIT）、12306 官方公开数据/接口、Voyage 1.1.5 功能参考。
- `THIRD_PARTY_NOTICES.md`：新增“四十一、R80…”章节，记录 60s MIT 许可、端点清单、缓存说明、12306 站名资产哈希与权利声明。
- 许可副本：`licenses/60s-API-MIT.txt` 与 `app/src/main/assets/licenses/60S_API_MIT.txt`。
- 经验文件：`workspace/experience/qingfeng-toolbox-r80-voyage-network-life.md`。
- 长程状态：`.long-horizon/loop-state.json` R80 循环与 `.long-horizon/brain/` 节点/图谱更新，仅提交 `.long-horizon/`。

## 七、风险与后续

1. **编译验证待授权**：当前所有“已实现/已修复”仅指源码与静态检查层面。建议授权后先跑最小 Kotlin 编译（如 `:app:compileDebugKotlin`），确认新增 Compose 页面、图标、OkHttp/CookieJar API 无类型/签名问题，再考虑真机。
2. **外部接口稳定性**：60s API 有 429/1015 限流与个别省份 522；12306 有风控/维护/查询路径变动风险。页面已做缓存、提示与重试，但上线前应真机再核验一次。
3. **金价三类报价为空**：60s 当前样例只返回 metals；若上游补全 stores/banks/recycle，本页动态行解析可直接展示，但字段兼容性需真实数据回归。
4. **12306 Cookie/Referer**：当前只读流程在命令行实测通过；Android WebView 无关（直接用 OkHttp），但需真机网络环境确认无额外 TLS/地区限制。
5. **下一批候选**：剩余 LIFE 8 项中，`steps` 可在获得编译/真机许可后按传感器实现；`express`/`apple_serial`/`us_stock_daily` 需找到授权清晰、稳定的公开 API 或开源数据源；`xianyu_heihua` 不建议继续扩展敏感词库。
6. **Voyage 1.1.5 其它变化**：资源新增集中在音乐/悬浮小窗/短剧/电台提示，不属于 LIFE 分类；如需，可在后续轮单独核对并处理。

## 八、交付物

- `CHANGELOG_v2.6_R80.md`
- `reports/ROUND310_R80_VOYAGE_NETWORK_LIFE_20261224.md`
- 代码：`life/{LifeWeb,DailyBriefScreen,HistoryTodayScreen,HotBoardScreen,MarketScreens,RailwayScreen}.kt`
- 资产：`assets/life/railway_stations.json`、`assets/licenses/60S_API_MIT.txt`、`licenses/60s-API-MIT.txt`
- 接线与文档：`QfRoutes.kt`、`MainScreen.kt`、`LifeVoyageScreen.kt`、`ToolsScreen.kt`、`AppVersion.kt`、`OpenSourceScreen.kt`、`README.md`、`THIRD_PARTY_NOTICES.md`
- 长程：`.long-horizon/`（仅此目录提交 git）
- 非交付参考：本地 Voyage 1.1.5 APK 与 `/home/user/voyage-1.1.5-apktool`、`/home/user/60s_samples/`、`/home/user/r80_rail.json`