# ROUND307 · R77 Voyage 开源清单剩余组全量移植报告

日期：2026-12-24
工程：`/home/user/Doubao/chats/38458298403296514/src`
版本：清风工具箱 v2.6（`versionCode 26`，未变更）
前置：R73 候选清单（`reports/ROUND302_R73_CANDIDATE_LIST_20261223.md`）中 #34/#35/#39/#42/#43/#44/#45/#46；R76 已完成 #33/#36/#37/#38/#40/#41。

> 合规声明：按用户长期约束，**本轮未运行任何 Gradle 任务（sync / compile / test / assemble / package / build）**。所有结论来自源码静态核对与上游产物的 `javap`/源码比对，**不能替代编译与真机验证**。

## 一、目标与范围

用户指示“你说的全部做完”，即把 Voyage 1.1.4 开源清单剩余 B/C/D/E 组 8 个清单项全部落地，策略保持“直接移植/直用上游，不 clean-room 自研”。其中 6 项以新工具形态进入工具中心，2 项（Reorderable、Vico）增强既有页面，#46 以 Telephoto 替换既有看图缩放实现。

## 二、逐项交付

### #34 SMB 文件浏览（smbj 0.15.0）

- 依赖：`com.hierynomus:smbj:0.15.0`，排除 `org.slf4j:slf4j-api`（避免与工程 2.0.13 冲突）。
- 实现：`remotefs/SmbBrowserEngine.kt` 用 `SMBClient` → `connect(host)` → `Session.authenticate(AuthenticationContext(user, password.toCharArray(), domain))` → `connectShare(share) as? DiskShare`；`DiskShare.list(path)` 返回 `FileIdBothDirectoryInformation`，目录判定 `(attrs and FileAttributes.FILE_ATTRIBUTE_DIRECTORY.value) != 0L`，大小 `endOfFile`，mtime `lastWriteTime.toEpochMillis()`；文本预览 `openFile(path, EnumSet.of(SMB2AccessMask.GENERIC_READ), SMB2ShareAccess.ALL, SMB2CreateDisposition.FILE_OPEN, null).inputStream` 读上限 128KB，按 UTF-8 解码；`use`/finally 保证 `Session.close()` 与 `SMBClient.close()`，`join`/`parent` 纯路径归一。
- 界面：`RemoteFileBrowserScreen` 通用远程文件浏览器（地址/用户名/密码/共享名/目录输入、连接、返回上级、条目列表、文本预览对话框、错误提示）；`SmbBrowserScreen` 为薄壳（默认端口 445，密码框隐藏）。不保存凭据、不上传/删除/写入。
- 合规：`licenses/SMBJ_APACHE-2.0.txt` 与 assets 副本，注明传递依赖 slf4j-api（已排除）、bcprov-jdk18on、mbassador、asn-one。

### #35 SSH / SFTP 浏览（mwiede JSch 2.28.8）

- 依赖：`com.github.mwiede:jsch:2.28.8`。
- 实现：`remotefs/SftpBrowserEngine.kt` 用 `JSch().getSession(user, host, port)`、`session.setPassword(password)`、`session.setConfig("StrictHostKeyChecking", "no")`、`session.connect(10_000)`、`session.openChannel("sftp") as ChannelSftp`、`sftp.connect(10_000)`；`sftp.ls(path)` 返回 `Vector<LsEntry>`，过滤 `.`/`..`，`attrs.isDir`、`attrs.size`、`attrs.mTime` 映射 `RemoteEntry`；文本预览 `sftp.get(path, ByteArrayOutputStream)` 截断 128KB；finally 断开 channel 并在 session 已连接时断开。**不执行任何远程命令/Shell，不写文件。**
- 界面：`SftpBrowserScreen` 薄壳（默认端口 22）；与 SMB 共用 `RemoteFileBrowserScreen`。
- 合规：`JSCH_ISC.txt`。

### #39 Office 旧版文档（Apache POI 6.0.0）

- 依赖：`org.apache.poi:poi:6.0.0`、`org.apache.poi:poi-scratchpad:6.0.0`；**未引入 `poi-ooxml`**，因此不支持 `.xlsx/.docx/.pptx`，界面与错误信息明确提示。
- 实现：`filetools/OfficeLegacyEngine.kt`
  - `readSpreadsheet(bytes)`：`HSSFWorkbook(ByteArrayInputStream(bytes)).use`，`DataFormatter` 格式化每行（最多 200 行 × 50 列），输出工作表名、行列、单元格文本。
  - `readDocument(bytes)`：`WordExtractor(ByteArrayInputStream(bytes)).use` 取 `text`。
  - `readPresentation(bytes)`：`HSLFSlideShow(ByteArrayInputStream(bytes)).use`，逐页 `slide.textParagraphs` → `HSLFTextParagraph.getText(paragraphs)`。
  - `csvToXls(csv)`：手写 RFC 4180 风格 CSV 解析（支持双引号包裹、`""` 转义、引号内逗号与换行、`\r\n`/`\n` 归一），`HSSFWorkbook().use` 写 BIFF8 `.xls` 到 `ByteArrayOutputStream`，首行表头按文本、其余行可解析为 Double 的写数值、否则文本。上限 5000 行 × 200 列。
  - `kindOf(fileName)` 按后缀识别 `XLS/DOC/PPT/CSV/UNSUPPORTED`。
- 界面：`filetools/OfficeLegacyScreen.kt` 用 SAF `OpenDocument` 选 `.xls/.doc/.ppt` 或 `.csv` → 解析/转换为文本或 `.xls`；转换后 `CreateDocument("application/vnd.ms-excel")` 导出，底部注明仅旧版二进制格式。
- 合规：`APACHE_POI_APACHE-2.0.txt`，列明 commons-codec、commons-collections4、commons-io、commons-math3、log4j-api、SparseBitSet 等传递依赖。

### #42 Compose 小件：Kizitonwose Calendar 2.10.1 + Reorderable 3.1.0

- 依赖：`com.kizitonwose.calendar:compose:2.10.1`（MIT）、`sh.calvin.reorderable:reorderable:3.1.0`（Apache-2.0）。
- Calendar：新增 `ui/screens/KizitonwoseCalendarScreen.kt`（工具名“开源月历”，路由 `tool_calendar_pager`）。`rememberCalendarState(startMonth = today.minusMonths(2), endMonth = today.plusMonths(3), firstVisibleMonth = today, firstDayOfWeek = DayOfWeek.MONDAY)` + `HorizontalCalendar(state = calendarState, modifier = Modifier.weight(1f).fillMaxWidth(), calendarScrollPaged = true, dayContent = { day -> ... }, monthHeader = { month -> ... })`。选中日期后调用既有 `LunarCalendar.getLunarInfo(LocalDate)` 显示农历、节气、节日；非本月日期弱化显示；表头使用 `month.yearMonth` 与 `month.weekDays`。`CalendarDay.position` 的 `InDate/MonthDate/OutDate` 仅对 `MonthDate` 显示高亮。
- Reorderable：改造 `ui/screens/QuickToolPickerScreen.kt` 排序模式。`rememberLazyListState()` → `rememberReorderableLazyListState(quickListState) { from, to -> ... }`；`LazyColumn { items(selected.size, key = { selected[it] }) { index -> val route = selected[index]; ReorderableItem(state = reorderState, key = route) { isDragging -> SelectedQuickSortRow(... dragHandleModifier = Modifier.draggableHandle(), dragging = isDragging) } } }`。`onMove` 内读 `ToolLayoutStore.quickRoutes(context)`（保留仅存在于已选列表中的项），把 from 项移到 to 位置后 `ToolLayoutStore.setQuickRoutes(context, moved)`；`SelectedQuickSortRow` 新增 `dragHandleModifier`、`dragging` 参数与 `DragIndicator` 手柄，保留 ↑ ↓ 微调按钮。移除旧的 `LazyListScope.itemsIndexed` 排序块。
- 合规：`KIZITONWOSE_CALENDAR_MIT.txt`、`REORDERABLE_APACHE-2.0.txt`。

### #43 Vico 3.2.3

- 依赖：`com.patrykandpatrick.vico:compose:3.2.3`（Apache-2.0）。Voyage 原列 3.3.1 的 AAR 元数据 `minCompileSdk=37` 且依赖 Compose 1.12.0，工程 compileSdk 36 / Compose BOM 2026.06.01（ui 1.11.4）不可用，锁定 3.2.3（Compose 1.11.0，`minCompileSdk=36`）。
- 实现：`reader/ReaderHubScreen.kt` 的 `ReadingPulseStrip` 删除旧 7 日柱图 Row，改为 Vico `CartesianChartHost`：
  - `val vicoModelProducer = remember { CartesianChartModelProducer() }`；`LaunchedEffect(week) { runCatching { vicoModelProducer.runTransaction { lineModel { series(week.map { (it.seconds / 60.0).coerceAtLeast(0.0) as Number }) } } } }`；
  - `val chartLine = LineCartesianLayer.rememberLine(fill = LineCartesianLayer.LineFill.single(Fill(chartColor)), areaFill = LineCartesianLayer.AreaFill.single(Fill(chartColor.copy(alpha = 0.14f))))`；`rememberLineCartesianLayer(lineProvider = LineCartesianLayer.LineProvider.series(listOf(chartLine)))`；
  - `VerticalAxis.rememberStart(valueFormatter = CartesianValueFormatter.decimal(0, suffix = " 分"))`；`HorizontalAxis.rememberBottom(valueFormatter = CartesianValueFormatter { _, value, _ -> weekdayLabels[value.toInt().coerceIn(0, weekdayLabels.lastIndex)] })`（映射到“一…日”，非空字符串，避免库内空白 check）；
  - `rememberCartesianChart(chartLayer, startAxis = ..., bottomAxis = ...)`；`ProvideVicoTheme(VicoTheme(candlestickCartesianLayerColors = VicoTheme.CandlestickCartesianLayerColors(bullish = chartColor, neutral = outline, bearish = error), columnCartesianLayerColors = listOf(chartColor), lineCartesianLayerColors = listOf(chartColor), lineColor = outlineVariant, textColor = onSurfaceVariant)) { CartesianChartHost(chart = readChart, modelProducer = vicoModelProducer, modifier = Modifier.fillMaxWidth().height(128.dp)) }`；
  - 外层保留“今日阅读”“连续 N 天 · 最长 N 天 · 累计 N 分钟”文案与既有进度条/热力图逻辑，删除 `chartRevealed/chartGrow/weekMax` 等旧柱图变量与旧 `Canvas` 柱图绘制。
- 合规：`VICO_APACHE-2.0.txt`。

### #44 mocharealm lyrics（lyrics-core 0.4.5 + lyrics-ui 1.0.19）

- 依赖：`com.mocharealm.accompanist:lyrics-core:0.4.5`、`com.mocharealm.accompanist:lyrics-ui:1.0.19`（Apache-2.0）。Voyage 原列 lyrics-ui 2.0.0-rc.4 需 `minCompileSdk=37` 与 Compose 1.12；锁定 1.0.19 + core 0.4.5。
- 实现：
  - `media/MochaLyricsCodec.kt`：`AutoParser().parse(text)` 得到 `SyncedLyrics`；优先取 `KaraokeLine.MainKaraokeLine`（按开始时间排序，`syllables` → `LyricWord(text = content, startMs = start.toLong(), endMs = end.toLong())`，行时间取首末音节；`translation` 附在同一行 `translation` 字段），无音节时回退 `SyncedLine`；`KaraokeLine.AccompanimentKaraokeLine` 与其它未识别 `ISyncedLine` 子类在 `else -> null` 分支被忽略（仅主歌词行进入 `LyricLine` 列表，未做伴奏行合并）。保持 `LyricLine` 既有时间单位（毫秒）与 `LyricWord` 字段；`phonetic` 映射到 `romanization`，未映射 `romanizationWords`。
  - `LyricParser.parseAny`：既有 MeloX `parseAny` 结果为空时 `runCatching { MochaLyricsCodec.toLyricLines(text) }.getOrDefault(emptyList())`，不改变已有路径优先级。
  - `media/LyricsStudioScreen.kt`（工具名“歌词工坊”，路由 `tool_lyrics_studio`）：内置 LRC（带 `[00:12.34]` 时间标签与翻译）、TTML（`<p begin="..." end="...">` + `<span begin end>` 音节）两套示例，可编辑；解析后显示行数/音节数/格式标识；播放进度滑块（0–总时长）驱动 `KaraokeLyricsView(listState = rememberLazyListState(), lyrics = synced, currentPosition = { positionMs }, onLineClicked = {}, onLinePressed = {}, modifier = ..., textColor = onSurface, useBlurEffect = false)`；播放/暂停/重置模拟进度；解析错误 Snackbar/文本提示。
- 合规：`MOCHAREALM_LYRICS_APACHE-2.0.txt`（登记 lyrics-core、lyrics-ui；未引入 gaze-capsule，因 1.0.19 不依赖）。

### #45 LuaJ 3.0.1

- 依赖：`org.luaj:luaj-jse:3.0.1`（MIT）。
- 实现：`texttools/LuaScriptEngine.kt` 每次运行新建 `Globals()`，只 `load` `JseBaseLib`、`Bit32Lib`、`TableLib`、`StringLib`、`CoroutineLib`、`JseMathLib`；**未安装** `IoLib`、`OsLib`、`PackageLib`、`LuajavaLib`（注释与界面安全说明均写明）；把 `STDOUT/STDERR` 重定向到 `PrintStream(ByteArrayOutputStream, true, "UTF-8")`；`globals.load(script, chunkName).call()` 执行；`capture.flush()` 后按 UTF-8 转字符串，超过 32,000 字符截断并追加提示；返回值 `LuaValue` 非 nil 时 `tojstring()` 作为 `returnValue`，与输出、耗时组成 `LuaRunResult(output, returnValue, elapsedMs)`；`LuaError` 被包装为 `IllegalStateException`（消息含已产生的部分输出与“Lua 错误：…”），由页面 `runCatching.onFailure` 展示；finally 关闭 `PrintStream`。
- 界面：`texttools/LuaScriptScreen.kt`（工具名“Lua 脚本”，路由 `tool_lua`）提供 3 个示例（斐波那契、表排序、字符串/位运算等）、运行、清空输出、复制输出、耗时显示、沙箱说明与输出文本域；运行在 `rememberCoroutineScope` + `withContext(Dispatchers.IO)` 上，主线程不阻塞。
- 合规：`LUAJ_MIT.txt`。

### #46 Telephoto 0.19.0

- 依赖：`me.saket.telephoto:zoomable:0.19.0` + `me.saket.telephoto:zoomable-image:0.19.0`（Apache-2.0）；不引入 `zoomable-image-coil3`（工程为 Coil 2.7.0 + `coil-compose`）。
- 实现：`imageviewer/ImageViewerScreen.kt`
  - `val zoomState = rememberZoomableState(zoomSpec = ZoomSpec(maxZoomFactor = 5f))` 替换 `rememberZoomState(maxScale = 5f)`；
  - `Modifier.zoomable(state = zoomState, onClick = { chromeVisible = !chromeVisible })` 替换旧 `zoomable(...)`；
  - 重置按钮 `zoomState.reset()` → `zoomState.resetZoom()`（suspend，位于 coroutineScope.launch）；
  - 旧 `net.engawapg.lib:zoomable:1.6.1` 依赖从 `app/build.gradle.kts` 移除并注释说明；全工程 `app/src` 与 `app/build.gradle.kts` grep `engawapg` 为 0。
- 合规：`TELEPHOTO_APACHE-2.0.txt`。

## 三、接入与展示清单

| 项 | 文件 | 变更 |
|---|---|---|
| 路由常量 | `ui/QfRoutes.kt` | +6：`TOOL_SMB`、`TOOL_SFTP`、`TOOL_OFFICE_LEGACY`、`TOOL_CALENDAR_PAGER`、`TOOL_LUA`、`TOOL_LYRICS_STUDIO` |
| 导航目的地 | `ui/MainScreen.kt` | +6 composable 分支 |
| 深链白名单 | `MainActivity.kt` | `sanitizeRoute` +6 |
| 工具中心 | `ui/screens/ToolsScreen.kt` | +6 ToolItem（SMB 文件浏览/网络/`FolderShared`；SSH / SFTP/网络/`Terminal`；Office 旧版文档/文件/`Description`；开源月历/生活/`CalendarViewDay`；Lua 脚本/开发/`Code`；歌词工坊/媒体/`MusicNote`），条目 96→102 |
| 开源合规页 | `ui/screens/OpenSourceScreen.kt` | +R77 分组 10 条 OssItem |
| 公告 | `core/AppVersion.kt` | 顶部 R77 公告（2026-12-24） |
| 许可 | `licenses/`、`app/src/main/assets/licenses/` | 各 +9 文件 |
| 文档 | `CHANGELOG_v2.6_R77.md`、`THIRD_PARTY_NOTICES.md` 第三十八节、`reports/ROUND302…` R77 状态、本报告 | 已写 |

## 四、依赖版本与工程兼容性核对

基于 `/home/user/qf_r77_libs/` 下载的 POM、Gradle Module Metadata、AAR 内 `META-INF/com/android/build/gradle/aar-metadata.properties`：

- 工程：`compileSdk = 36`、Compose BOM `2026.06.01`（ui 1.11.4）、Kotlin 2.3.21、Coil 2.7.0。
- vico 3.3.1：`minCompileSdk=37` → 不可用；3.2.3：`minCompileSdk=36`，compose-ui 1.11.0 → 可用，锁定 3.2.3。
- lyrics-ui 2.0.0-rc.4：`minCompileSdk=37` → 不可用；1.0.19：`minCompileSdk=1`，依赖 compose 1.10.2 与 lyrics-core 0.4.5 → 可用。
- 其余：smbj 0.15.0、jsch 2.28.8、poi 6.0.0、calendar 2.10.1、reorderable 3.1.0、luaj-jse 3.0.1、telephoto 0.19.0 的 `minCompileSdk` 均 ≤36。
- 未引入传递项：`gaze-capsule`（lyrics-ui 1.0.19 不依赖）、`zoomable-image-coil3`（Coil 版本不匹配）、`poi-ooxml`（清单 #39 仅旧版格式需求）。

## 五、静态验证记录（无 Gradle）

> 以下为手工静态核对，执行日期 2026-12-24；因用户禁止编译，未运行 `./gradlew`。

1. **括号平衡**：自定义词法剥离注释/字符串后对 12 个新增 Kotlin 文件与 9 个修改文件统计 `{} / () / []`，全部相等（0 失败）。
2. **路由三处一致**：6 个常量在 `QfRoutes.kt`（各 1 处 `const val`）、`MainScreen.kt`（各 1 处 `composable(QfRoutes.X)`）、`MainActivity.kt`（各 1 处白名单）均命中。
3. **工具计数**：`grep -c '^    ToolItem("' ToolsScreen.kt` = **102**（R76 后 96 + 6）。
4. **依赖坐标**：`app/build.gradle.kts` 命中 smbj、jsch、poi + poi-scratchpad、kizitonwose calendar:compose、reorderable、vico:compose、lyrics-core、lyrics-ui、luaj-jse、telephoto:zoomable、zoomable-image。
5. **版本**：`versionCode = 26`、`versionName = "2.6"`。
6. **许可**：`licenses/` 与 `app/src/main/assets/licenses/` 各 9 个 R77 文件齐全。
7. **旧依赖清理**：`grep -rn "engawapg" app/src app/build.gradle.kts` = 0。
8. **API 签名核对**：逐一用 `javap`/解压源码核对（详见下表）。

| 库 | 关键签名 | 结论 |
|---|---|---|
| smbj 0.15.0 | `DiskShare.list(String)`、`FileIdBothDirectoryInformation.getFileName/getFileAttributes/getEndOfFile/getLastWriteTime`、`FileAttributes.FILE_ATTRIBUTE_DIRECTORY`、`SMBClient.close` | 匹配 |
| JSch 2.28.8 | `JSch.getSession(String,String,int)`、`Session.setPassword(String)`、`setConfig(String,String)`、`openChannel(String)`、`ChannelSftp.ls(String): Vector<LsEntry>`、`get(String,OutputStream)`、`SftpATTRS.isDir/size/mTime` | 匹配 |
| POI 6.0.0 | `HSSFWorkbook(InputStream)`、`WordExtractor(InputStream).getText`、`HSLFSlideShow(InputStream)`、`HSLFTextParagraph.getText(List)`、`DataFormatter.formatCellValue(Cell)` | 匹配（HSSFWorkbook/WordExtractor/HSLFSlideShow 均为 Closeable） |
| Calendar 2.10.1 | `HorizontalCalendar(state, calendarScrollPaged, dayContent, monthHeader, modifier)`、`rememberCalendarState(startMonth,endMonth,firstVisibleMonth,firstDayOfWeek,outDateStyle)`、`CalendarDay.position: DayPosition` | 匹配（具名参数） |
| Reorderable 3.1.0 | `rememberReorderableLazyListState(LazyListState, onMove: suspend (from,to)->Unit)`、`LazyItemScope.ReorderableItem(state,key,modifier,enabled,animateItemModifier,content: ReorderableCollectionItemScope.(isDragging)->Unit)`、`ReorderableCollectionItemScope.draggableHandle()` | 匹配 |
| Vico 3.2.3 | `CartesianChartHost(chart, modelProducer, modifier)`、`rememberCartesianChart(vararg layers, startAxis, bottomAxis, ...)`、`rememberLineCartesianLayer(lineProvider)`、`LineCartesianLayer.Companion.rememberLine(fill, stroke, areaFill, ...)`、`VerticalAxis.rememberStart(valueFormatter)`、`HorizontalAxis.rememberBottom(valueFormatter)`、`CartesianValueFormatter.decimal(decimalCount, suffix)`、`CartesianValueFormatter { context, value, verticalAxisPosition -> ... }`、`CartesianChartModelProducer.runTransaction { lineModel { series(Collection<Number>) } }`、`ProvideVicoTheme`、`VicoTheme(...)` | 匹配（实际参数名为 `fill` 而非 `lineFill`；Lambda 为 3 参数且不可返回空白字符串；series 显式 `as Number`） |
| lyrics-core 0.4.5 / ui 1.0.19 | `AutoParser().parse(String): SyncedLyrics`、`KaraokeLine.MainKaraokeLine.syllables/translation/start/end`、`KaraokeSyllable(content,start,end,phonetic)`、`SyncedLine(content,translation,start,end)`、`KaraokeLyricsView(listState, lyrics, currentPosition: ()->Int, onLineClicked, onLinePressed, modifier, textColor, useBlurEffect, ...)` | 匹配（具名参数） |
| LuaJ 3.0.1 | `Globals()`、`Globals.load(String,String): LuaValue`、`Globals.STDOUT/STDERR: PrintStream`、`JseBaseLib/JseMathLib/Bit32Lib/TableLib/StringLib/CoroutineLib`、`LuaError` | 匹配 |
| Telephoto 0.19.0 | `rememberZoomableState(zoomSpec: ZoomSpec)`、`ZoomSpec(maxZoomFactor)`、`Modifier.zoomable(state, onClick)`、`ZoomableState.resetZoom()`（suspend） | 匹配 |

9. **人工语义复核发现并修复 2 处编译级问题**：`ToolsScreen.kt` 新增的“歌词工坊”条目行尾缺少逗号（会导致 `toolItems` 列表语法错误），已补 `,`；`QuickToolPickerScreen.kt` 误写 `import sh.calvin.reorderable.draggableHandle`（该函数是 `ReorderableCollectionItemScope` 的成员扩展、不是顶层函数，会导致 unresolved reference），已删除导入，调用点位于 `ReorderableItem` 内容接收者内可正常解析。修复后重新检查括号平衡与 `ToolItem` 条目计数（102）。

已排除的已知静态风险（检查后确认）：`ByteArrayOutputStream.toString(Charsets.UTF_8)` 在 SFTP 实现中未使用（改用 `bytes.toString(Charsets.UTF_8)` 的 ByteArray 扩展）；`SftpBrowserEngine` 的 `Vector` 已导入；`OfficeLegacyScreen` 的 `lazy.items` 已导入；`OfficeLegacyEngine` 的 `HSLFTextParagraph.getText(List)` 为静态方法；`QuickToolPickerScreen` 的 `draggableHandle` 位于 `ReorderableItem` 内容接收者内；`ReaderHubScreen` 已清旧柱图变量。

## 六、不确定性、局限与未做

1. **未编译**：按要求未运行 Gradle/Kotlin 编译器，因此 import 解析、类型推断、Compose 编译器插件与 AAR 传递依赖能否通过，只能等编译验证；静态核对存在漏检可能（尤其 Vico DSL 泛型、lyrics-ui Compose 1.10.2 与工程 1.11.4 的二进制兼容性、Telephoto 0.19.0 与 Compose 1.11.4 的 API 兼容性）。
2. **未真机**：SMB/SFTP 无真实服务器联调；POI 无真实 .xls/.doc/.ppt 样本；LuaJ 与 Calendar/Reorderable/Lyrics/Telephoto 未做运行时或视觉验收。
3. **无网络权限声明变化**：SMB/SFTP 复用工程既有 INTERNET 权限；若未来运行时发现 network security 或主线程限制，需在编译验证阶段处理。
4. **未做 KVM/仪器测试**：与 R75/R76 相同，未新增测试代码；`MochaLyricsCodec`、`OfficeLegacyEngine.csvToXls` 等纯 Kotlin 逻辑适合在允许编译后补 JVM 单测。
5. **历史遗留**：R75 报告“五、验证记录”仍为占位、R75 未编译未打包，与 R77 无关但未在本轮处理。
6. **交付物性质**：本轮交付的是可编译候选源码与文档，不可宣称“已验证可用”或“已发布”。

## 七、文件清单

新增源码（12）：
- `app/src/main/java/com/toolbox/allinone/remotefs/SmbBrowserEngine.kt`
- `app/src/main/java/com/toolbox/allinone/remotefs/SftpBrowserEngine.kt`
- `app/src/main/java/com/toolbox/allinone/remotefs/RemoteFileBrowserScreen.kt`
- `app/src/main/java/com/toolbox/allinone/remotefs/SmbBrowserScreen.kt`
- `app/src/main/java/com/toolbox/allinone/remotefs/SftpBrowserScreen.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/OfficeLegacyEngine.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/OfficeLegacyScreen.kt`
- `app/src/main/java/com/toolbox/allinone/texttools/LuaScriptEngine.kt`
- `app/src/main/java/com/toolbox/allinone/texttools/LuaScriptScreen.kt`
- `app/src/main/java/com/toolbox/allinone/media/MochaLyricsCodec.kt`
- `app/src/main/java/com/toolbox/allinone/media/LyricsStudioScreen.kt`
- `app/src/main/java/com/toolbox/allinone/ui/screens/KizitonwoseCalendarScreen.kt`

修改源码（11）：`media/LyricParser.kt`、`ui/screens/QuickToolPickerScreen.kt`、`reader/ReaderHubScreen.kt`、`imageviewer/ImageViewerScreen.kt`、`ui/QfRoutes.kt`、`ui/MainScreen.kt`、`MainActivity.kt`、`ui/screens/ToolsScreen.kt`、`ui/screens/OpenSourceScreen.kt`、`core/AppVersion.kt`、`app/build.gradle.kts`。

许可（18）：`licenses/` 与 `app/src/main/assets/licenses/` 各 9 份（见 CHANGELOG）。

文档：`CHANGELOG_v2.6_R77.md`、`reports/ROUND307_R77_OPEN_SOURCE_PORT_20261224.md`、`README.md`（R77 条目）、`THIRD_PARTY_NOTICES.md`（第三十八节）、`reports/ROUND302_R73_CANDIDATE_LIST_20261223.md`（状态更新）。
