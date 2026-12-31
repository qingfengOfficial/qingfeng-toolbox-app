# Round306 · 清风工具箱 R76 A 组开源库移植报告（2026-12-23）

- 工程：`/home/user/Doubao/chats/38458298403296514/src`
- 版本：**2.6 / versionCode 26（未变，未升 2.7）**
- 范围：用户确认的 Voyage 1.1.4 开源清单 A 组 #33、#36、#37、#38、#40、#41
- 方式：Maven 直接依赖上游库并调用公开 API，未复制源码、未修改上游类文件
- 构建：**本轮未运行 Gradle / compile / assembleRelease / 打包（遵守用户编译权限约束）**

## 一、完成项

| 编号 | 项目（许可证） | 实现摘要 | 关键文件 |
|---:|---|---|---|
| #33 | SnakeYAML Engine 2.10（Apache-2.0） | YAML 1.2 解析/校验/统计、YAML→JSON、JSON→YAML、格式化；关闭重复键、别名上限 50、码点上限 2,000,000；块风格 2 空格缩进 | `texttools/YamlEngine.kt`、`texttools/YamlToolScreen.kt` |
| #36 | NanoHTTPD 2.3.1（BSD-3-Clause） | SAF 目录浏览 HTML、流式下载、可选 PUT 上传（512MB 上限）、路径穿越拦截、访问日志回调；离开页面自动停服 | `network/QfHttpFileServer.kt`、`network/HttpFileServerScreen.kt`、`network/LocalAddress.kt` |
| #37 | weupnp 0.1.4（LGPL-2.1+） | UPnP IGD 网关发现、外网 IP、映射枚举、添加（5 参数 `addPortMapping`）/删除；MulticastLock；添加/删除表单与确认弹窗 | `network/UpnpPortMapper.kt`、`network/UpnpPortMappingScreen.kt` |
| #38 | dnsjava 3.6.5（BSD-3-Clause） | 10 种记录类型 A/AAAA/MX/TXT/NS/CNAME/SOA/SRV/CAA/PTR；系统/Cloudflare/Google 解析器；TTL 与 RDATA；PTR 反向；5 秒超时；保留原预设批量 | `network/DnsLookup.kt`、`ui/screens/NetworkDiagnosticsScreen.kt` |
| #40 | exp4j 0.4.8 + Commons Math 3.6.1（Apache-2.0） | 表达式改 exp4j（自定义 ln/log/log10/log2/round 等与角度制三角，支持 `^ %`、隐式乘法、新增 `xʸ`）；统计面板含描述统计与一元线性回归 | `ui/screens/calculator/{CalculatorViewModel.kt,StatisticsEngine.kt,StatisticsCard.kt}`、`ui/screens/CalculatorScreen.kt` |
| #41 | unit-api 2.2 + Indriya 2.2.4（BSD-3-Clause） | 新增 18 个 SI 扩展类别 / 67 个单位（电学、磁学、放射性、压力、质量/时间扩展、光学）；用 `UnitConverter` 生成系数；原 19 类/113 单位保留，合计 37 类/180 项 | `units/IndriyaCatalog.kt`、`ui/screens/ConverterScreen.kt` |

## 二、接线与入口
- `ui/QfRoutes.kt` 新增 `TOOL_YAML`、`TOOL_HTTP_SERVER`、`TOOL_UPNP`。
- `ui/MainScreen.kt` 注册 3 个新 `composable`；`MainActivity.sanitizeRoute()` 加入白名单。
- `ui/screens/ToolsScreen.kt` 新增 3 个 `ToolItem`，并更新计算器与单位换算说明；工具中心 93 → 96。
- `ui/screens/OpenSourceScreen.kt` 新增「R76 开源库直用」分组 9 条。
- `core/AppVersion.kt` 新增置顶公告 `v2_6_upstream_port_r76_yaml_http_upnp_dns_stats_units_2026_12_23`；版本仍 2.6 / 26。

## 三、依赖与许可
- `app/build.gradle.kts` 新增：
  - `org.snakeyaml:snakeyaml-engine:2.10`
  - `org.nanohttpd:nanohttpd:2.3.1`
  - `org.bitlet:weupnp:0.1.4`
  - `dnsjava:dnsjava:3.6.5`（排除 `org.slf4j:slf4j-api`，复用工程 2.0.13）
  - `net.objecthunter:exp4j:0.4.8`
  - `org.apache.commons:commons-math3:3.6.1`
  - `javax.measure:unit-api:2.2`
  - `tech.units:indriya:2.2.4`（排除 `javax.xml.bind:jaxb-api`、`jakarta.inject:jakarta.inject-api`；传递 `uom-lib-common:2.2`）
- 新增 9 份许可副本到 `licenses/` 与 `app/src/main/assets/licenses/`：
  - `SNAKEYAML_ENGINE_APACHE-2.0.txt`、`EXP4J_APACHE-2.0.txt`、`COMMONS_MATH3_APACHE-2.0.txt`
  - `NANOHTTPD_BSD-3-CLAUSE.txt`、`DNSJAVA_BSD-3-CLAUSE.txt`、`INDRIYA_BSD-3-CLAUSE.txt`、`UNIT_API_BSD-3-CLAUSE.txt`、`UOM_LIB_COMMON_BSD-3-CLAUSE.txt`
  - `WEUPNP_LGPL-2.1.txt`
- `THIRD_PARTY_NOTICES.md` 新增第三十七节并修正 Indriya 类别数为 18 类/67 单位、合计 37 类/180 项。

## 四、验证记录

### 4.1 独立 JVM 小样例（仅上游 jar，不触发工程构建）
上游 jar / pom / sources 与验证样例位于 `/home/user/qf_r76_libs/`：
- `ExpTest.java` / `ExpTest2.java`：exp4j 的 `^`、`%`、隐式乘法、`custom()` 覆盖 `sin`/`fact` 等通过。
- `YamlTest.java`：SnakeYAML Engine `Load`/`Dump`、重复键拒绝、中文输出不转义通过。
- `IndTest.java`：Indriya `UnitConverter` 的电学/压力/放射性换算系数通过，运行期无需 jakarta.inject。

### 4.2 静态核对
- 换算器计数脚本复核：原 `ConvCategory` 19 类 / `UnitDef` 113 项；`IndriyaCatalog` 18 类 / 67 项；合计 37 类 / 180 项。
- 工具中心 `ToolItem(` 统计 96 项（原 93 + 新增 3）。
- 许可副本 `licenses/` 与 `assets/licenses/` 各 9 份齐全。
- DNS 类型/解析器 Chip 改为显式条件分支，规避可空 composable 推断风险。
- `QfHttpFileServer` 静态入口限定为 `NanoHTTPD.newFixedLengthResponse/newChunkedResponse/MIME_*`，状态用 `Response.Status.*`。
- `README.md`、候选清单 #33–#46 状态、`CHANGELOG_v2.6_R76.md`、本报告已更新。

### 4.3 未验证（受编译权限约束）
- 未运行 Kotlin 编译，以下写法仅人工静态核对：
  - exp4j `object : ExpFunction(...) { override fun apply(vararg args: Double) }` 的 Kotlin/Java varargs 覆盖；
  - NanoHTTPD 嵌套类型导入与 `serve(IHTTPSession): Response` 签名；
  - SnakeYAML Engine `JSONTokener.nextClean()` 与 dnsjava `Lookup.setCache(null)`；
  - 新 Compose 页面图标/组件导入与 `OpenDocumentTree` 回调；
  - `StatisticsCard` 的 `String.format(Locale.US, ...)`；
  - `ConverterScreen` 顶层 `converterCategories` 运行时初始化。
- 未做真机/模拟器运行验证（HTTP 局域网访问、UPnP 网关发现、DNS 多解析器、计算器/统计/换算 UI 交互）。
- 未打包 APK、未更新正式包目录。

## 五、未做 / 边界
- A 组后续候选 #34 SMB（smbj 0.15.0）、#35 SSH/SFTP（jsch 2.28.8）、#39 POI 6.0.0、#42 Compose 小件、#43 vico、#44 mocharealm lyrics、#45 luaj、#46 telephoto 未开始，等待用户选择下一组。
- HTTP 服务器明文无鉴权，仅建议可信局域网临时使用；无 Range 断点下载。
- UPnP 仅 IGD、仅 UPnP（不含 NAT-PMP/PCP），映射租期固定为永久，需手动删除。
- YAML 有 2,000,000 码点上限；DNS 未含 DNSSEC；统计回归不处理缺失值；单位换算不含货币。
- R75 遗留：`ROUND305_R75_OPEN_SOURCE_PORT_20261223.md` 验证章节仍为占位；R75 至今未编译/打包；不完整 release APK 不可交付。需等用户明确允许后再统一编译验证 R75 + R76。