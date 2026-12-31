# 清风工具箱 v2.6 · R77 变更记录（Voyage 开源清单剩余组全量落地）

日期：2026-12-24
版本：`versionName = "2.6"`、`versionCode = 26`（保持不变）
范围：Voyage 1.1.4 开源清单剩余 B/C/D/E 组 #34 / #35 / #39 / #42 / #43 / #44 / #45 / #46，全部直接依赖或薄封装上游公开 API，不 clean-room 重写。

> 重要：按用户既有约束，**本轮未运行 Gradle / compile / assembleRelease / 打包 / 构建**，以下为源码、依赖声明、路由、许可与文档交付，静态核对不能替代真机与编译验证。

## 一、新增工具（工具中心 96 → 102）

| 清单 | 工具 | 依赖（锁定版本） | 代码 | 说明 |
|---|---|---|---|---|
| #34 | SMB 文件浏览 | `com.hierynomus:smbj:0.15.0`（Apache-2.0，排除 slf4j-api） | `remotefs/SmbBrowserEngine.kt`、`RemoteFileBrowserScreen.kt`、`SmbBrowserScreen.kt` | SMB2/SMB3 连接共享，目录浏览 + UTF-8 文本预览（≤128KB），凭据不落盘；每次短连接并在 finally 关闭 share/client |
| #35 | SSH / SFTP 浏览 | `com.github.mwiede:jsch:2.28.8`（ISC / Revised BSD） | `remotefs/SftpBrowserEngine.kt`、`SftpBrowserScreen.kt` | SFTP 目录浏览、mtime/size、UTF-8 文本预览；只开 sftp channel，不执行 Shell 命令 |
| #39 | Office 旧版文档 | `org.apache.poi:poi:6.0.0` + `poi-scratchpad:6.0.0`（Apache-2.0） | `filetools/OfficeLegacyEngine.kt`、`OfficeLegacyScreen.kt` | `.xls`（HSSF 单元格）、`.doc`（WordExtractor）、`.ppt`（HSLFSlideShow 逐页文本）；CSV → BIFF8 `.xls` 经 SAF 导出；明确不支持 OOXML（未引入 poi-ooxml） |
| #42a | 开源月历 | `com.kizitonwose.calendar:compose:2.10.1`（MIT） | `ui/screens/KizitonwoseCalendarScreen.kt` | 上游 `HorizontalCalendar` + `rememberCalendarState` 分页月历（前后 2/3 年），点选日期显示既有 `LunarCalendar` 农历、节气、节日 |
| #44 | 歌词工坊 | `com.mocharealm.accompanist:lyrics-core:0.4.5` + `lyrics-ui:1.0.19`（Apache-2.0） | `media/MochaLyricsCodec.kt`、`media/LyricsStudioScreen.kt` | AutoParser 解析 LRC/TTML/增强 LRC；`KaraokeLyricsView` 逐字预览，可播放/暂停/重置模拟进度；`LyricParser.parseAny` 在原 MeloX 路径无结果时回退到同款 AutoParser |
| #45 | Lua 脚本 | `org.luaj:luaj-jse:3.0.1`（MIT） | `texttools/LuaScriptEngine.kt`、`LuaScriptScreen.kt` | Lua 5.2 离线运行，三套示例；沙箱只加载 Base/Bit32/Table/String/Coroutine/Math，禁用 io/os/package/luajava，输出 32K 截断 |

## 二、组件增强（非新增工具）

- **#42b Reorderable 3.1.0**（`sh.calvin.reorderable:reorderable`，Apache-2.0）：`QuickToolPickerScreen` 的“调整顺序”模式由 `rememberReorderableLazyListState` + `ReorderableItem` + `draggableHandle` 接管，长按右侧手柄拖动，保留 ↑↓ 微调；`ToolLayoutStore.setQuickRoutes` 写回并即时同步首页。
- **#43 Vico 3.2.3**（`com.patrykandpatrick.vico:compose`，Apache-2.0）：阅读统计 `ReadingPulseStrip` 的 7 日阅读柱图替换为 `CartesianChartHost` 折线图，数据为每日阅读分钟数，X 轴周一至周日、Y 轴“分”；自定义 `VicoTheme` 适配应用主题色。
- **#46 Telephoto 0.19.0**（`me.saket.telephoto:zoomable` + `zoomable-image`，Apache-2.0）：`ImageViewerScreen` 从 `net.engawapg.lib:zoomable:1.6.1` 迁移到 `Modifier.zoomable(state = rememberZoomableState(ZoomSpec(maxZoomFactor = 5f)))`，单击显隐工具栏、重置缩放改为 `resetZoom()`；旧 zoomable 依赖声明已移除。工程使用 Coil 2.7.0，因此**未引入 `zoomable-image-coil3`**。

## 三、版本取舍（compileSdk 36 约束）

| 清单项 | Voyage 1.1.4 版本 | 本轮锁定 | 原因（上游 AAR/module 元数据核对） |
|---|---|---|---|
| #43 Vico | 3.3.1 | **3.2.3** | 3.3.1 `minCompileSdk=37`、依赖 Compose 1.12.0；3.2.3 `minCompileSdk=36`、Compose 1.11.0、Kotlin 2.3.21 |
| #44 lyrics-ui | 2.0.0-rc.4 | **1.0.19** | 2.0.0-rc.4 `minCompileSdk=37`、Compose 1.12.0；1.0.19 `minCompileSdk=1`、Compose 1.10.2、Kotlin 2.3.10 |
| #44 lyrics-core | 0.5.1 | **0.4.5** | 0.5.1 与 lyrics-ui 2.0.0-rc.4 配套；1.0.19 与 core 0.4.5 配套（JVM jar） |
| #34 smbj | 0.15.0 | 0.15.0 | compileSdk 兼容；`slf4j-api` 排除，复用工程本地 2.0.13 |
| #42 Calendar | 2.10.1 | 2.10.1 | `minCompileSdk=1`，Compose 依赖低于工程 BOM |
| #42 Reorderable | 3.1.0 | 3.1.0 | `minCompileSdk=1` |
| #46 Telephoto | 0.19.0 | 0.19.0 | `minCompileSdk=1`，Compose 1.8.0 低于工程 BOM |

未引入 mocharealm `gaze-capsule`（lyrics-ui 1.0.19 不依赖；Voyage 清单中的 gaze 是 lyrics-ui 2.x 传递项，本轮按锁定版本实际依赖登记）。

## 四、接入与路由

- `ui/QfRoutes.kt` 新增 6 个常量：`TOOL_SMB`、`TOOL_SFTP`、`TOOL_OFFICE_LEGACY`、`TOOL_CALENDAR_PAGER`、`TOOL_LUA`、`TOOL_LYRICS_STUDIO`。
- `ui/MainScreen.kt` 新增 6 个 `composable(...)` 目的地。
- `MainActivity.kt` 的 `sanitizeRoute()` 白名单同步允许 6 个新路由。
- `ui/screens/ToolsScreen.kt` 新增 6 个 `ToolItem`：网络 2（SMB/SSH-SFTP，需联网 badge/offline=false）、文件 1（Office 旧版文档）、生活 1（开源月历）、开发 1（Lua 脚本）、媒体 1（歌词工坊），工具中心条目数 96 → **102**。
- `core/AppVersion.kt` 顶部新增 R77 公告（日期 2026-12-24）；`ui/screens/OpenSourceScreen.kt` 新增 R77 开源库分组（10 条）；`THIRD_PARTY_NOTICES.md` 新增第三十八节。

## 五、许可与合规

新增许可副本（`licenses/` 与 `app/src/main/assets/licenses/` 各 9 份，内容一致）：

- `SMBJ_APACHE-2.0.txt`（含 slf4j-api / bcprov / mbassador / asn-one 传递依赖说明）
- `JSCH_ISC.txt`（ISC / Revised BSD）
- `APACHE_POI_APACHE-2.0.txt`（含 commons-codec/collections4/io/math3、log4j-api、SparseBitSet 说明；未引入 poi-ooxml）
- `KIZITONWOSE_CALENDAR_MIT.txt`（MIT）
- `REORDERABLE_APACHE-2.0.txt`（Apache-2.0）
- `VICO_APACHE-2.0.txt`（Apache-2.0）
- `MOCHAREALM_LYRICS_APACHE-2.0.txt`（Apache-2.0）
- `LUAJ_MIT.txt`（MIT）
- `TELEPHOTO_APACHE-2.0.txt`（Apache-2.0，注明不引入 coil3 扩展）

## 六、静态核对与未做项

- 静态核对（未运行 Gradle，详见 `reports/ROUND307_R77_OPEN_SOURCE_PORT_20261224.md`）：
  - 新增 12 个 Kotlin 文件与 9 个修改文件括号平衡检查通过；
  - 6 个路由在 QfRoutes / MainScreen / MainActivity 三处一致；
  - 工具中心条目数 102；版本保持 2.6 / 26；旧 `engawapg` 引用清零；
  - 9 份许可在 `licenses/` 与 `assets/licenses/` 成对存在；
  - 上游 API 签名逐项按下载的 jar/sources 核对（smbj、JSch、POI、Vico、Calendar、Reorderable、lyrics-core/ui、LuaJ、Telephoto）；
  - 收尾人工复核修复 2 处编译级问题：`ToolsScreen.kt`“歌词工坊”条目补逗号；`QuickToolPickerScreen.kt` 删除不存在的 `sh.calvin.reorderable.draggableHandle` 顶层导入（成员扩展在 `ReorderableItem` 接收者内直接可用）。
- **未做**：Gradle 同步/编译/单测、真机或模拟器运行、SMB/SFTP 实际服务器联调、POI 真实样本解析、Telephoto/lyrics-ui 视觉验收。以上需用户明确允许编译后补做。
