# 清风工具箱 v2.6 · R76 变更日志（2026-12-23）

版本基线：**versionName 2.6 / versionCode 26 保持不变**，未升 2.7。本轮按用户确认的 **A 组** 落地 Voyage 1.1.4 开源清单 **#33、#36、#37、#38、#40、#41**：全部通过 Maven 直接依赖上游库并调用其公开 API（未复制源码、未修改上游类）。

> 构建状态：按用户约束「未经明确允许不得编译」，本轮 **未运行 Gradle / compile / assembleRelease / 打包**；只完成源码、路由、依赖声明、许可副本、开源页与文档。全部改动尚未编译验证，下列结论来自独立 JVM 小样例实测（仅依赖 jar，不涉及工程）与静态核对。

## 新增工具（工具中心 93 → 96）

### 1. YAML 工具（#33，SnakeYAML Engine 2.10，Apache-2.0）
- 依赖：`org.snakeyaml:snakeyaml-engine:2.10`（YAML 1.2 Core Schema）。
- `texttools/YamlEngine.kt`：直接调用 `Load` / `Dump`；`LoadSettings` 关闭重复键（`setAllowDuplicateKeys(false)`）、别名上限 50、码点上限 2,000,000；`DumpSettings` 块风格、2 空格缩进、行宽 120。
  - 能力：YAML 校验与结构统计（键数量、最大嵌套深度、顶层类型）、YAML → 格式化 JSON、JSON → YAML、YAML 规范化输出、异常行列提示。
  - 不设置 `setUseUnicodeEncoding(true/false)`（独立样例实测该开关会改变中文输出，默认即可保持中文不转义）。
- `texttools/YamlToolScreen.kt`：4 个模式 chips（校验统计 / 转 JSON / JSON 转 YAML / 格式化）、多行输入、示例、输出卡片、一键复制、耗时（ms）与错误提示。
- 路由：`QfRoutes.TOOL_YAML` → `YamlToolScreen`（文本分类）。

### 2. HTTP 文件服务器（#36，NanoHTTPD 2.3.1，BSD-3-Clause）
- 依赖：`org.nanohttpd:nanohttpd:2.3.1`。
- `network/QfHttpFileServer.kt`：继承 `NanoHTTPD` 并重写 `serve(IHTTPSession)`；`start(5000, false)` 启动；静态入口全部显式限定为 `NanoHTTPD.newFixedLengthResponse` / `newChunkedResponse` / `MIME_*`。
  - 浏览：把系统目录选择器授权的 SAF 目录树渲染为 HTML 目录页（文件名、大小、修改时间、上级目录），文件按长度走 `newFixedLengthResponse` 流式下载（未知长度走 `newChunkedResponse`），并加 `Content-Disposition` / `Cache-Control: no-store` / `X-Content-Type-Options: nosniff`。
  - 上传（可选开关）：接受浏览器上传页的 `PUT ?dir=&name=`，原始 body 读取 `files["content"]`，限制 512MB、拒绝非法文件名/不存在的目录，写入前校验 SAF 写权限。
  - 安全：拒绝 `..`、反斜杠、空段与越界路径；未开启上传返回 403；目录授权失效显示中文提示页。
  - 日志：`onLog(时间, 方法, 路径, 状态, 说明)` 回调供页面展示。
- `network/HttpFileServerScreen.kt`：`OpenDocumentTree` 选择共享目录并持久化 URI 权限（读写授权失败时回退只读）、端口输入（默认 8080，1–65535 校验）、允许上传开关、启动/停止、显示 `http://局域网IP:端口/`、复制/用浏览器打开、访问日志列表与清空；离开页面 `DisposableEffect` 自动停服。
- `network/LocalAddress.kt`：抽取 `pickLanIpv4()` 供 HTTP 服务器与 UPnP 页面共用。
- 路由：`QfRoutes.TOOL_HTTP_SERVER` → `HttpFileServerScreen`（网络分类）。

### 3. UPnP 端口映射（#37，weupnp 0.1.4，LGPL-2.1-or-later）
- 依赖：`org.bitlet:weupnp:0.1.4`。
- `network/UpnpPortMapper.kt`：直接封装 `GatewayDiscover`（可设超时）`discover()`、`validGateway`、`GatewayDevice`：
  - `discover()` 返回网关友好名称、型号、本地地址、外网 IP、服务类型；
  - `addMapping(externalPort, internalPort, internalClient, protocol, description)` 调 5 参数 `addPortMapping`（租期固定 0=永久）；
  - `deleteMapping(externalPort, protocol)`；
  - `listMappings()` 通过 `portMappingNumberOfEntries` + `getGenericPortMappingEntry(index, PortMappingEntry)` 枚举，附带条目全字段。
- `network/UpnpPortMappingScreen.kt`：申请并持有 `WifiManager.MulticastLock` 后后台线程发现；展示网关信息卡；添加表单（外部端口、内部端口、内部客户端 IP、协议 TCP/UDP 下拉、描述），内部 IP 默认取网关本地地址或 `pickLanIpv4()` 并可编辑；映射列表卡片（外→内、客户端、协议、描述、启用状态）与删除确认 `AlertDialog`；状态/错误提示与刷新按钮。
- 边界：仅支持 UPnP IGD（不覆盖 NAT-PMP/PCP）；路由器未开启 UPnP 或 AP 隔离时无法发现；部分路由器拒绝查询映射表（返回空列表并提示）。
- 路由：`QfRoutes.TOOL_UPNP` → `UpnpPortMappingScreen`（网络分类）。

## 功能增强

### 4. DNS 完整记录查询（#38，dnsjava 3.6.5，BSD-3-Clause）
- 依赖：`dnsjava:dnsjava:3.6.5`，Gradle 排除 `org.slf4j:slf4j-api` 以复用工程 libs 的 2.0.13。
- `network/DnsLookup.kt`：
  - 支持 10 种记录类型：`A`、`AAAA`、`MX`、`TXT`、`NS`、`CNAME`、`SOA`、`SRV`、`CAA`、`PTR`；
  - 解析器：系统默认、Cloudflare（1.1.1.1）、Google（8.8.8.8）；自定义解析器用 `SimpleResolver(server).setTimeout(Duration.ofSeconds(5))`，`lookup.setCache(null)` 避免跨解析器缓存污染；
  - PTR 用 `ReverseMap.fromAddress(target)` 生成反向域名；`Lookup(Name, Type)` + `lookup.run()`，映射 `SUCCESSFUL / HOST_NOT_FOUND / TYPE_NOT_FOUND / TRY_AGAIN / UNRECOVERABLE` 为中文文案；
  - 结果包含类型、名称、TTL、RDATA 文本（`Record.rdataToString()`）。
- `ui/screens/NetworkDiagnosticsScreen.kt`：DNS 模式新增记录类型 chips、解析器 chips、独立 `dnsResults` 状态与 IO 线程查询、`DnsResultCard` 卡片；保留原「预设批量」：仅当记录类型为 A 且解析器为系统时批量查询预设域名，其他组合对当前目标做单次完整查询。
- 说明：TXT/CAA/MX 等多值记录按条展示；DNSSEC 记录未纳入本轮。

### 5. 计算能力增强（#40，exp4j 0.4.8 + Commons Math 3.6.1，Apache-2.0）
- 依赖：`net.objecthunter:exp4j:0.4.8`、`org.apache.commons:commons-math3:3.6.1`。
- `ui/screens/calculator/CalculatorViewModel.kt`：私有 `ExpressionParser` 由自写递归下降改为 exp4j `ExpressionBuilder(source).functions(...).build().evaluate()`。
  - `custom()` 用 `object : ExpFunction(name, argc) { override fun apply(vararg args: Double) = block(args) }` 注册/覆盖函数：`ln`、`log`（常用对数，覆盖 exp4j 自然对数默认行为）、`log10`、`log2`、`floor`、`ceil`、`round`、`abs`、`exp`、`sqrt`、`cbrt`、`square`、`cube`、`inv`、`fact`、`signum`；角度制时覆盖 `sin/cos/tan/asin/acos/atan`。
  - 运算符：`+ - * / ^ %`、括号、隐式乘法（如 `2(3+1)`）；`π` 归一化为 `pi`；长度上限 2000；`enterFunction("pow")` 插入 `^`。
- `ui/screens/CalculatorScreen.kt`：`SCIENTIFIC_FUNCTIONS` 加入 `"xʸ" to "pow"`（24 个函数正好 3 行 × 8）；在科学计算区下方接入 `StatisticsCard()`。
- `ui/screens/calculator/StatisticsEngine.kt`：Commons Math `DescriptiveStatistics` 计算样本数、总和、均值、中位数(P50)、方差、标准差、P25、P75、最小值、最大值；`SimpleRegression` 对「每行两个数」计算斜率、截距、相关系数 r、决定系数 R²（至少 2 行、x 不全相同才输出）。
- `ui/screens/calculator/StatisticsCard.kt`：多行数据输入框（空格/逗号/换行分隔）、统计指标宫格、回归结果卡、解析错误提示、输入变化实时计算。

### 6. 单位换算增强（#41，unit-api 2.2 + Indriya 2.2.4，BSD-3-Clause）
- 依赖：`javax.measure:unit-api:2.2`、`tech.units:indriya:2.2.4`（排除 `javax.xml.bind:jaxb-api`、`jakarta.inject:jakarta.inject-api`；传递 `uom-lib-common:2.2`）。独立 JVM 实测无需上述注入依赖。
- `units/IndriyaCatalog.kt`：用 Indriya `Units.*` + `MetricPrefix.*` 注册 18 个类别、67 个单位；换算系数统一用 `unit.getConverterTo(base).convert(1.0).toDouble()` 生成，避免手写常数。
  - 类别：电流、电压、电阻、电导、电荷、电容、电感、磁通量、磁感应强度、放射性活度、吸收剂量、等效剂量、压力、质量（SI 扩展）、时间（SI 扩展）、发光强度、光通量、光照度，共 18 类。
- `ui/screens/ConverterScreen.kt`：原手写 19 类（113 单位）保留，列表改为 `converterCategories = 原列表 + IndriyaCatalog.categories()`，合计 **37 类 / 180 个换算项**；副标题动态显示「37 类单位 · 含 JSR-385 / Indriya SI 扩展」，底部注明新增类目来源。
- 说明：温度仍走原有带偏移的摄氏/华氏/开尔文换算函数（线性系数不适用于温标偏移）。

## 路由、入口与公告
- `ui/QfRoutes.kt`：新增 `TOOL_YAML`、`TOOL_HTTP_SERVER`、`TOOL_UPNP`。
- `ui/MainScreen.kt`：注册 3 个 `composable`（`YamlToolScreen`、`HttpFileServerScreen`、`UpnpPortMappingScreen`）。
- `MainActivity.kt`：`sanitizeRoute()` 白名单加入 3 个新路由，防外部路由注入。
- `ui/screens/ToolsScreen.kt`：新增 3 个 `ToolItem`（YAML 工具—文本，HTTP 文件服务器—网络，UPnP 端口映射—网络，均标「移植」）；更新计算器、单位换算描述为新能力与新数量；工具数 93 → 96。
- `ui/screens/OpenSourceScreen.kt`：新增「R76 开源库直用」分组 9 条（SnakeYAML Engine、NanoHTTPD、weupnp、dnsjava、exp4j、Commons Math、unit-api、Indriya、uom-lib-common）。
- `core/AppVersion.kt`：置顶 R76 公告 `v2_6_upstream_port_r76_yaml_http_upnp_dns_stats_units_2026_12_23`；版本仍 2.6 / 26。

## 新增依赖与许可副本
- `app/build.gradle.kts`：新增 R76 依赖块（见上）。
- `licenses/` 与 `app/src/main/assets/licenses/` 各新增 9 份：
  - `SNAKEYAML_ENGINE_APACHE-2.0.txt`、`EXP4J_APACHE-2.0.txt`、`COMMONS_MATH3_APACHE-2.0.txt`
  - `NANOHTTPD_BSD-3-CLAUSE.txt`、`DNSJAVA_BSD-3-CLAUSE.txt`、`INDRIYA_BSD-3-CLAUSE.txt`、`UNIT_API_BSD-3-CLAUSE.txt`、`UOM_LIB_COMMON_BSD-3-CLAUSE.txt`
  - `WEUPNP_LGPL-2.1.txt`（LGPL：仅以未修改的 Maven jar 动态链接形式分发，源码可从上游获取）
- `THIRD_PARTY_NOTICES.md` 新增第三十七节。

## 静态核对与独立验证
- 独立 JVM 小样例（`/home/user/qf_r76_libs/`，只依赖下载的上游 jar，不触发工程构建）：
  - `ExpTest.java` / `ExpTest2.java`：exp4j 的 `^`、`%`、隐式乘法、自定义函数覆盖 `sin`（角度制）与 `fact` 通过；
  - `YamlTest.java`：SnakeYAML Engine `Load`/`Dump`、重复键报错、中文输出不转义通过；
  - `IndTest.java`：Indriya `UnitConverter` 对电学/压力/放射性等换算系数实测通过，且运行期不要求 jakarta.inject。
- 源码静态核对：DNS 类型/解析器 Chip 改为显式条件分支避免可空 composable 推断风险；换算器数量用脚本复核（原 19 类/113 项 + 新增 18 类/67 项 = 37 类/180 项）；工具中心数量按 `^    ToolItem("` 统计复核为 96；`javap` 核对 NanoHTTPD/weupnp/Indriya 方法字段无缺失。
- 静态复核顺带加固：HTTP 上传在未带 Content-Length 时按临时文件实际大小复核 512MB 上限；HTML/SVG/XML/脚本等非媒体文件下载改为 `attachment`，避免上传内容在服务器同源执行脚本；启动失败时清理已创建的 NanoHTTPD 实例。
- 未验证：Kotlin 编译（含 exp4j `override fun apply(vararg args: Double)` 的 Kotlin 覆盖写法、NanoHTTPD 嵌套类型导入、Compose 页面图标/组件导入）、真机/模拟器运行、APK 打包与安装；需等用户明确允许后再编译验证。

## 已知边界与风险
- HTTP 服务器仅监听明文 HTTP，无鉴权；仅建议在可信局域网临时开启，用后即停；部分 Android 版本后台/息屏后可能被系统限制。
- UPnP 依赖路由器启用 IGD；映射为永久租期（weupnp `addPortMapping` 固定 0），需用户手动删除。
- YAML 工具使用 SnakeYAML Engine 2.10；体积上限 2,000,000 码点，超大文件可能提示超限。
- dnsjava 查询超时 5 秒；系统解析器行为受设备 DNS 配置影响；PTR 仅对 IP 地址有效。
- 计算器 `^` 为右结合幂、`%` 为取模；`0^-1`、负数开方等返回 NaN 提示；统计回归为普通最小二乘，不处理缺失值。
- 单位换算新增类别不包含货币、温度偏移重复项；部分 Indriya 单位名称使用英文缩写（如 μA、mA）。
- 本轮未编译、未打包、未发布 APK；不完整 release APK 不可交付。