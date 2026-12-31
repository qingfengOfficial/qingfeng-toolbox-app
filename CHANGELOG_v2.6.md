# 清风工具箱 v2.6 更新公告记录

> 记录时间：2026-12-17（UTC+8）  
> 版本基线：versionName 2.6 / versionCode 26（迭代期版本号保持冻结）

## 一、天气地图与接口

- 新增全国天气地图几何与绘制层，补齐风级单位、预警详情和刷新提示。
- 新增国内免 Key 天气接口，主界面六个天气入口可独立降级，接口失败不阻塞原有天气链路。
- 预警按严重度去重排序，修复重复预警与空详情。

## 二、音乐播放与歌词

- 重做播放页音频区域：唱片旋转舞台、主题背景与分区信息，减少整页重组。
- 歌词改为逐字擦除绘制，使用单调帧时钟驱动，修复歌词变色卡顿。
- 进度条、旋转状态和罗马音开关拆分处理，降低播放页重组范围。

## 三、阅读器

- 分页增加 180ms 防抖，保留旧页过渡并重做顶底栏。
- 搜索高亮拆分静态字形层与覆盖层，支持滚动、覆盖、平移和仿真翻页共用。
- 批注存储新增 8 本 LRU 内存缓存；翻页拖动改为单条可取消 Job，减少卡顿和回弹。

## 四、工具页面补强

- 放大镜：双指缩放、1/2/5/10x 快捷倍率、冻结/恢复预览、后台保存 PNG、相机错误重试。
- 单位换算：扩展到 18 类 110+ 单位，新增加速度、力、扭矩、流量与最近换算记录；记录可恢复、单条删除和清空。
- 计算器：记忆运算（M+/M-/MR/MC）、22 个科学函数、小数阶乘 Gamma 近似、本地自动保存历史、实时预览与结果复制。
- 水平仪：接入真实加速度传感器与低通滤波气泡水平仪，支持校准归零与无传感器降级。
- 手电筒：常亮、SOS、爆闪、屏幕白光与频闪周期调节。
- 颜色工具：HSV/CMYK、对比度检测、配色方案与保存色板。
- 网速工具：延迟/抖动/丢包统计、真实下载测速与实时速度曲线。
- 番茄钟：每完成 4 个专注自动进入长休，结束提示音，进度环平滑动画。
- 计时器：秒表支持暂停/继续、计次差值、最快/最慢圈标记与清空；倒计时新增 9 个快捷预设、时分秒自定义、环形进度、暂停/继续、响铃震动与上次时长记忆。
- 密钥保管箱：新增搜索、分类筛选、最近更新/按名称排序、已显示密钥 15 秒自动隐藏、删除二次确认，以及编辑时密钥显隐切换与输入校验。
- 白噪音：新增 8 档定时预设与 1–240 分钟自定义、结束前 15 秒平滑渐弱、播放呼吸动效与音色切换过渡、上次音色/音量/定时记忆，并清理界面中的参考名称。
- 备份恢复：选择备份文件后先解析预览时间、版本与各类记录数量，确认后才合并恢复；新增最近 6 次备份/恢复记录（不含文件路径）与清空。
- 文字工具：新增「行处理」模式（保序去重、去空行、排序、倒序、去首尾空白、行号增删），统计补充空行/非空行/最长行/不重复行，结果支持撤销，正则增加位置查找、匹配统计、仅保留或删除匹配；修复连续十六进制解码错误。
- 诊断日志：异步读取与文件名/内容搜索，新增崩溃/含错误/含警告筛选与数量徽标、日志摘要、单条删除确认；复制/分享改为后台读取全文并给出操作反馈，导出失败也会明确提示。

## 五、稳定性与动效修复

- 日历跨月选中日越界夹紧、全天事件置顶；计时器改用单调时钟并补结束提示音；二维码位图不再回收正在显示对象；汇率合并为单次请求消除竞态。
- 修复计算器历史记录固定高度无法滚动与重复键崩溃风险，历史列表改为可滚动并支持复制。
- 修复全局卡片和点击反馈在关闭动效后按压缩放仍执行的问题，并增加轻量按压高亮。
- 单位换算结果切换增加淡入缩放过渡，历史记录支持列表项动画。

## 六、设计审查与触控／弹层修复

- 全量静态审查 Compose 界面后，统一放大高频小触控目标：音乐收藏搜索清除/取消收藏、音乐搜索历史删除/收藏、首页清除与收藏、快捷工具栏移除、天气城市胶囊与移除、看图器翻页、手感步进、文件浏览器顶栏、备忘录操作与清单移除、待办删除、计算器与颜色复制、密钥保管箱隐藏、音源删除。
- 音乐账号歌单、音源 API 设置、音源生态、阅读器目录/书签与正文搜索底部弹层补 `imePadding()`（阅读器同时补 `navigationBarsPadding()`），避免软键盘遮挡输入框与底部内容。
- 阅读器目录搜索条由 34dp 紧凑条改为约 44dp 高并换成 36dp 图标清除按钮；目录/书签胶囊最小高度 40dp。
- 阅读器正文搜索面板去掉固定 320dp 列表高度，改为 `heightIn(max = 320.dp)`；关键字为空时显示输入提示并隐藏误导性的 0 条计数。
- 设置页“自定义底部导航”弹窗列表增加 `heightIn(max = 320.dp)`，小屏与横屏不撑出弹窗。
- 复核嵌套滚动、状态栏双内边距与规则编辑器容器的静态命中，未确认到需改动项；剩余设计债详见 `reports/ROUND287_DESIGN_USABILITY_AUDIT_20261217.md`。

## 七、组件评估与开源移植

- Compose BOM：评估升级至 `2026.12.00`，其要求 AGP 9.1 与 compileSdk 37，且 Material 3 1.5.0 稳定版移除了当前大量使用的 expressive API；本轮保留与 AGP 8.13.2 / SDK 36 兼容的 `2026.06.01` BOM 和 `material3:1.5.0-alpha18`，`app`、`feature-yunx`、`module-chart` 三个模块配置保持一致，不引入半升级状态。
- 移植高星开源计算器项目的小数阶乘 Gamma 函数（Lanczos 近似，GPL-3.0 兼容改写）。
- 参考高星开源换算项目补充加速度、力、扭矩、流量四类换算因子（GPL-3.0）。
- 上游来源、许可证与改动范围同步记入 `THIRD_PARTY_NOTICES.md` 与应用内“开源与合规”页。

## 八、验证记录

- 本轮改动完成后执行 `:app:compileDebugKotlin --offline` 增量编译通过（`BUILD SUCCESSFUL`），并运行静态回归；白噪音与备份恢复增强后再次执行增量编译验证。
- 设计审查轮（Round287）只执行单模块 `:app:compileDebugKotlin --offline --max-workers=1`，`BUILD SUCCESSFUL in 2m 31s`，60 个任务中 58 个 up-to-date；未执行 `assemble`、未全量打包；静态回归 `tools/test_round_v31_design_audit.py` 通过。
- 验证详情见 `TASK` 验证日志与 `tools/test_round_*.py` 输出。
## 九、网盘解析公告清理、主题自定义与通知中心深化

- 网盘解析：移除解析页顶栏公告入口；内嵌到清风工具箱时跳过公告启动检查、关闭公告浮层并禁止启动公告弹窗，避免出现独立应用公告；独立入口行为保持不变。
- 主题字体：新增 `theme_font_family`（默认 / 无衬线 / 衬线 / 等宽），标题与正文、标签统一跟随；纳入主题监听与 `.qftheme` 导入导出白名单，限制合法取值。
- 主题方案：新增 `ThemeProfileStore`，本机保存当前主题完整快照（配色、字体、壁纸、圆角、导航、玻璃、动效与对比度），上限 12 个，同名覆盖；主题工作室支持命名保存、摘要展示、一键应用与确认删除。
- 主题工作室体验：壁纸改为异步采样解码的真实缩略预览；操作反馈从页面底部文字改为 Snackbar，删除方案前二次确认；风格卡显示名称改为中性描述（圆角卡片 / 暖纸主题 / 清朗风格）。
- 通知中心：新增关键字搜索（标题、正文、来源）、来源筛选与横向筛选条、筛选计数、清除筛选与重置；区分“暂无通知历史”和“没有符合条件的通知”；清空历史改为二次确认；通知卡片补充可跳转箭标，删除按钮统一 40dp。
- 验证：`:app:compileDebugKotlin --offline --max-workers=1` 增量编译通过（`BUILD SUCCESSFUL in 3m 58s`，仅编译 `feature-yunx` 与 `app` 必要任务，未执行 `assemble` / 全量打包）；`tools/test_round_v32_theme_notify.py` 静态回归通过。版本号保持 2.6 / versionCode 26。

## 十、Material 3 Expressive 新组件接入

- 全局主题：`ToolboxTheme` 改用 `MaterialExpressiveTheme`，注入 `MotionScheme.expressive()`；用户关闭应用动效或系统关闭动画时自动切换为 `MotionScheme.standard()`。颜色、字体、圆角与背景体系保持不变。
- 新增 `QfExpressiveComponents.kt`：
  - `QfLoadingMark`：包装 Material 3 Expressive `LoadingIndicator`（形状形变加载动画）。
  - `QfWavyProgress` / `QfWavyLoadingProgress`：确定/不确定波浪进度条，可在暂停或完成时归零振幅。
  - `QfExpressiveEmptyArt`：径向光晕 + 缓慢旋转几何片 + 中央图标容器的空态/状态插图，关闭动效时旋转静止。
- 分段控件：`QfSegmentedTabs` 改为 Material 3 Expressive `ButtonGroup` + `ToggleButton` 连接式按钮组（≤4 项均分并自动形变，>4 项保留横向滚动），触控高度提升到 44dp。
- 通用状态组件：`QfLoadingPanel` 改用形状形变加载器并补主副文案；`QfEmptyPanel` 改用 Expressive 空态插图；`QfMetricTile` 图标容器增加细描边与圆角层次。
- 主题工作室演示进度条改用 `QfWavyProgress`；设置页与主题工作室的风格名称统一为中性描述（圆角卡片 / 暖纸主题 / 清朗风格）。
- 验证：只执行 `:app:compileDebugKotlin --offline --max-workers=1` 单模块增量编译，`BUILD SUCCESSFUL in 1m 48s`（60 个任务中 58 个 up-to-date，未执行 `assemble` / 全量打包）；`tools/test_round_v33_expressive_ui.py` 静态回归通过。

## 十一、导航动效、卡片柔光与组件展示深化

- 底部玻璃胶囊导航：选中图标弹性放大至 1.10x、未选中/选中标签透明度过渡、选中指示层改为渐变高光并补细描边，外壳顶部增加一条不拦截输入的细高光；切换 Tab 触发轻触感；关闭应用动效时位移与缩放直接 snap，不执行连续动画。
- 统一卡片表面：`QfSurface` 增加顶部柔光渐变层（玻璃/原生/清朗风格生效，暖纸与圆角卡片保持纯平面），让卡片有轻量光照层次而不改变前景对比度。
- 主题工作室：`.qftheme` 导入/导出改为 Material 3 Expressive `ButtonGroup` 连接式动作按钮组，带图标与统一中缝，替代并排独立按钮。
- 设计规范预览：新增「Expressive 新组件」卡片，现场演示连接式分段按钮、形状形变加载器、波浪进度条与几何光晕空态插图。
- 验证：`:app:compileDebugKotlin --offline --max-workers=1` 单模块增量编译通过（`BUILD SUCCESSFUL in 1m 48s`，58/60 任务 up-to-date，未执行打包）；期间一次编译失败已修正选中层背景 Brush/Color 重载混用问题后复编通过；`tools/test_round_v34_nav_polish.py` 静态回归通过。

## 十二、液态玻璃胶囊导航重做

- 真实背景模糊：仅在玻璃胶囊导航显示时，将 `NavHost` 内容层登记为 Haze 源（`Modifier.haze`），`LiquidCapsuleNav` 使用 `hazeChild(shape=胶囊)` 模糊并折射背后滚动的卡片与文字；其他导航样式不增加模糊开销。
- 光学层：新增 Canvas 绘制环境折光斑、跟随选中 Tab 平滑移动的镜面镜头高光、底部反射月牙；外壳使用多段渐变折射边描边 + 内沿细高光。
- 选中胶囊：补顶部镜面顶光与底部冷色反光，让选中“透镜”与外壳有明确材质区分；玻璃底色在支持模糊的设备上降低遮盖（约 0.56 邻域），不支持模糊的设备自动提高不透明度（约 0.88 邻域）兜底识读。
- 主题兼容：暖纸、圆角卡片、清朗风格仍分别使用各自原生表面，不被液态玻璃光学层覆盖；动效开关仍控制位移/缩放。
- 验证：`:app:compileDebugKotlin --offline --max-workers=1` 单模块增量编译通过（`BUILD SUCCESSFUL in 1m 37s`，58/60 任务 up-to-date，未打包）；期间补齐 `fillMaxWidth` 导入后复编通过；`tools/test_round_v35_liquid_glass_nav.py` 静态回归通过。

## 十三、悬浮工具条、分体按钮与容器式形变加载器

- 组件层 `QfExpressiveComponents.kt`：
  - `QfFloatingToolbar`：封装 Material 3 Expressive `HorizontalFloatingToolbar`，统一胶囊外形、`surfaceContainerHigh` 容器色与 6dp 展开投影，内容可直接放入工具按钮。
  - `QfSplitButton` / `QfSplitMenuItem`：封装 `SplitButtonLayout` + `SplitButtonDefaults.LeadingButton/TrailingButton`，主操作与下拉变体在视觉上合体、按压缩放内侧圆角；菜单项支持禁用态。
  - `QfContainedLoadingMark`：封装 `ContainedLoadingIndicator`，以主题色柔和容器承托形变图形；`QfLoadingMark` 与 `QfContainedLoadingMark` 均显式传入 `MaterialShapes` 的圆形/四边/七边/九边多边形轮转序列。
- 实际页面接入：
  - 文件浏览页 `FileBrowserScreen.kt` 的底部多选操作栏由整宽 `Surface + Row` 改为悬浮在底部居中的胶囊工具条，保留 7 个操作与横向滚动，图标+短标签并统一禁用透明度。
  - 主题工作室 `ThemeStudioScreen.kt` 的方案名称输入框改为整行，保存入口改为分体按钮：主按钮保存方案，下拉项「保存并立即应用」在保存成功后直接应用当前主题并重建界面。
  - 通用 `QfLoadingPanel` 改用 44dp `QfContainedLoadingMark`，列表卡片内的加载态更有容器层次。
  - 设计规范预览页新增「悬浮工具栏与分体按钮」卡片，展示悬浮工具条、分体按钮下拉与容器加载器。
- 验证：只执行 `:app:compileDebugKotlin --offline --max-workers=1` 单模块增量编译，`BUILD SUCCESSFUL in 1m 46s`（60 个任务中 58 个 up-to-date，未执行 `assemble` / 全量打包）；`tools/test_round_v36_new_components.py` 静态回归通过。

## 十四、依赖组件引入与全面 UI 增强

- 新增第三方依赖：`com.valentinilk.shimmer:compose-shimmer:1.5.0`（Apache-2.0，Maven Central 解析，已登记到「开源与合规」页），用于列表/详情加载态的微光骨架屏。
- 新增 `ui/theme/QfShimmer.kt`：
  - `QfShimmerPlaceholder`：统一圆角、颜色与共享 Shimmer 状态，遵循 `LocalMotionEnabled`，关闭应用动效时退回静态占位块。
  - `QfSkeletonList`：与列表卡片同形的骨架屏（圆形图标位 + 标题/副标题占位 + 尾部短占位），避免加载时整页转圈和布局跳动。
- 骨架屏接入：`StatisticsScreen`、`DataCenterScreen`、`GlobalSearchScreen`、`AppSearchScreen` 加载阶段改为展示 `QfSkeletonList` 与说明文字。
- 波浪进度全面替换：`BatchTaskScreen`、`ConversionTaskScreen`、`FilePreviewScreen`、`FileShareScreen`、`FileToolsScreen`、`ImageToolboxScreen`、`CloudDriveScreen`、`MusicDownloadScreen`、`VideoDownloadQueue`、`VideoDiscoveryScreen`、`VideoToolkitScreen`、`ApiDebuggerScreen`、`QuickToolPickerScreen` 的线性进度改为 `QfWavyProgress` / `QfWavyLoadingProgress`；完成后停止波动，快捷工具满额时停止波动，传输与下载进度统一 14–16dp 高度。
- 顶栏统一：`FileBrowserScreen`、`FileCleanerScreen`、`FileToolsScreen`、`ImageToolboxScreen`、`PdfToolboxScreen`、`PhoneLabScreen` 六个页面由裸 `TopAppBar` 改为 `QfTopAppBarBack` 卡片式返回顶栏，并补副标题。
- 设计规范预览补充微光骨架屏样例；版本号保持 2.6 / versionCode 26。
- 验证：联网解析 Shimmer 依赖后修复 4 处导入/参数错误，`:app:compileDebugKotlin --offline --max-workers=1` 增量编译 `BUILD SUCCESSFUL in 6m 24s`；补充开源合规页与预览页后再次增量编译 `BUILD SUCCESSFUL in 1m 39s`（60 个任务 58 个 up-to-date，未执行 `assemble` / 全量打包）；`tools/test_round_v37_ui_deps.py` 静态回归 29/29 通过。

## 十五、设置信息优化与数据修复（Round v38）

- 新增 `data/settings/SettingsTransfer.kt`：
  - 导出改为信封格式 `{format:"qingfeng-toolbox-settings",version:1,exportedAt,appVersion,settings:{...}}`，只写入白名单键（主题、导航、动效、天气单位与开关、通知/触觉、红外、工具布局），并排除 token/secret/password/cookie/credential/api_key/session/peer_/vault 等敏感键。
  - 导入逐项做类型与范围校验（枚举、`#RRGGBB`、浮点区间、整数区间、路由 CSV 与 JSON 数组），兼容旧版扁平 JSON；返回 `SettingsImportPlan`（值、忽略数量、警告、来源版本），设置页先弹确认框预览后再应用。
  - `resetDefaults` 清除可移植设置与设备壁纸 URI，返回实际重置数量。
- 设置页修复与交互增强（`SettingsScreen.kt`）：
  - 温度单位切换调用 `WeatherUnits.setFahrenheit`，风速单位调用 `WeatherUnits.setWindUnit`，并保留 `toolbox_prefs` 兼容键；旧版设置由 `WeatherUnits.init` 自动迁移到 `weather_units`。
  - 清除天气缓存改为清空 `weather_cache` 与 `weather_map_cache` 两个 SharedPreferences，同时在确认框展示缓存体积；保留 API Key 与城市。
  - 清除备忘录改为调用 `AppContainer.memo.clearAll()` 清空 Room 数据库，确认框显示待删除条数；清除后写入 `memo_seeded=true`，`MemoScreen` 不再自动补回 3 条示例备忘录。
  - 和风天气 Key 对话框：保存后更新状态，清空时同步移除与提示，副标题显示已保存尾号。
  - 温度单位、风速单位、显示模式、底部导航样式改为 `SettingsChoiceDialog` 单选弹窗；底部导航自定义弹窗增加已选 X/5 提示、整行点击与无效数量错误色。
  - 新增「恢复默认设置」二次确认；导入确认后同步天气单位并重建界面。
- 天气与触觉：
  - `WeatherUnits` 新增风速单位状态、`setWindUnit` 与 `windSpeedLabel`；`WeatherScreenV3` 的风力卡片在风向下方显示风速（km/h 或 m/s）。
  - `Theme.kt` 新增 `LocalHapticEnabled`，由 `toolbox_prefs["haptic"]` 提供并纳入偏好监听；`ThemeComponents.kt` 的 `qfClickable` 与 `LiquidCapsuleNav.kt` 的导航切换按开关触发轻触反馈。
- 领域接口：`MemoGateway` 新增 `suspend fun clearAll()`，`MemoRepository` 实现。
- 验证：`:app:compileDebugKotlin --offline --max-workers=1` 增量编译（首次发现 2 处类型/导入错误并修复，首次修复后 `BUILD SUCCESSFUL in 1m 46s`；补充旧版单位迁移后最终增量编译 `BUILD SUCCESSFUL in 1m 30s`）；`tools/test_round_v38_settings.py` 静态回归通过；未执行 `assemble` / 全量打包，无真机/模拟器。

## 十六、设置页分组与顺序重排（Round v38b）

- 按使用频率和功能类别重排 `SettingsScreen.kt` 的 `LazyColumn`：
  - 置顶「主题与外观」，卡片内按 主题风格 → 显示模式 → 自定义主题 → 系统动态取色 → 纯黑 AMOLED → 控件圆角 → 页面转场动画 → 主题工作室 → 底部导航样式 → 自定义导航模块 → 设计规范预览 排列。
  - 原「通用」与「自动化与通知」合并为「通知与交互」：通知开关、通知历史、自动化中心、通知聚合中心、触觉反馈同组。
  - 其后依次为「天气」「安全与凭据」「红外遥控」「数据与备份」「清理与重置」。
  - 原「数据与存储」拆为「数据与备份」（备份恢复、导出、导入、数据中心）和「清理与重置」（清除天气缓存、清除备忘录、恢复默认设置），危险操作集中并放到靠后位置。
  - 「调试与诊断」放在日常设置之后、「公告与更新」「关于」「作者」之前；顶部副标题同步说明新分组。
- 更新应用内公告与 CHANGELOG；仅增量编译验证，不做全量打包。

## 十七、按 Voyage 开源清单移植「称骨」组件（Round v38c）

- 依据 Voyage APK `assets/licenses/` 开源清单筛选：`chxb/chenggu` + `Ficere/tianji`（八字称骨数据，MIT）已随 `assets/bazi/classics.json` 的 `chenggu` 字段分发但此前未接入界面，本轮补全功能。
- 新增依赖 `cn.6tail:lunar:1.7.9`（MIT，Maven Central，无传递依赖，约 217 KB），用于公历转农历，保证称骨按农历年/月/日/时计算；已登记到「开源与合规」页。
- `bazi/BaziCalculator.kt`：
  - 新增 `BaziChenggu` 结果模型，`BaziResult.chenggu` 为可空字段。
  - 按农历年（60 甲子表）、农历月（闰月按本月计）、农历日（初一至三十）、时支（子至亥）分别取骨重（钱）并相加；输出 `2两9钱` 形式、农历日期、四段分项、男命/女命歌诀。
  - 时辰沿用真太阳时开关与 23:00 后子时的既有口径；歌诀缺失时保留空值由界面说明（女命最高 7 两 1 钱）。
- `ui/screens/BaziScreen.kt`：在日时断语之后新增「称骨 · 袁天罡歌诀」卡片，展示骨重、农历日期、年/月/日/时四段骨重、当前性别歌诀，并可展开查看另一性别歌诀；附口径与民俗参考提示。
- 开源登记：`OpenSourceScreen.kt` 增加 lunar-java 条目；更新八字数据条目说明。
- 未选择的清单项目：`cube-run`/`dino` 游戏与项目主线无关；`flipside`/`tank-trouble` 含专有美术音频授权不清晰；`fastboot` 需要 root 并打包原生可执行文件，风险高；`id-photo` 的 YuNet/MODNet 权重与运行时体积大，继续保留现有构图方案；`white-noise` 的 600+ 环境音需联网下载，未打包。
- 验证：`tools/test_round_v38c_chenggu.py` 13/13 通过；首次联网解析 lunar 依赖后增量编译 `:app:compileDebugKotlin --max-workers=1` 成功（`BUILD SUCCESSFUL in 1m 52s`）；未执行全量打包，未真机运行。
- 最终复编译：清理用户可见文案中的第三方名称后，`:app:compileDebugKotlin --offline --max-workers=1` `BUILD SUCCESSFUL in 1m 31s`。

## 十八、开源压缩、标识符与字符集探测组件（Round v38d）

- 依据 1.1.4 依赖清单筛选 5 个纯 Java/Kotlin 开源组件接入现有功能：
  - `net.lingala.zip4j:zip4j:2.11.6`（Apache-2.0）：文件浏览器压缩弹窗支持可选密码创建 AES-256 ZIP；加密 ZIP 解压支持密码输入。
  - `com.github.junrar:junrar:8.1.2`（UnRAR License，仅解压）：`.rar` 支持带密码或普通解压，文件预览新增 `.rar` 条目列表（最多 500 条）；修复头部加密 RAR 需在构造 `Archive(input, password)` 时传入密码的问题。
  - `com.github.f4b6a3:uuid-creator:6.1.1`（MIT）：随机工具新增 UUID v4 与时间有序 UUID v7。
  - `com.github.f4b6a3:ulid-creator:5.2.4`（MIT）：随机工具新增 26 位 ULID，可批量生成与复制。
  - `com.github.albfernandez:juniversalchardet:2.5.1`（MPL-1.1 OR GPL-2.0-or-later OR LGPL-2.1-or-later，按 LGPL-2.1-or-later 使用）：`FileTextDecoder` 对非 UTF-8 文本编码探测兜底。
- 安全与兼容：保留原 `compressToZip` / `decompressZip` 与 round131 目录穿越/大小上限实现；新增 ZIP/RAR 解压共用安全路径校验、条目数/单文件/总量限制、取消检查、失败回滚与缓存临时文件清理。仅解压 RAR，不复刻压缩算法。
- 开源登记：`OpenSourceScreen.kt` 登记 5 个组件用途、许可证与上游链接；`THIRD_PARTY_NOTICES.md` 增加 Round v38d 章节，源码许可放入 `licenses/`，运行时副本放入 `app/src/main/assets/licenses/`。
- 验证：
  - 新增 `app/src/test/java/com/toolbox/allinone/filetools/GithubPortLibrariesTest.kt`，`:app:testDebugUnitTest --tests ... --offline --max-workers=1` 通过 5/5（UUID v4/v7、ULID 有序、GB18030 探测、AES-256 ZIP 错密码拒绝/正确密码解压、头部加密 RAR 样本读取）。
  - 独立 JVM 实测 RAR 头部加密样本：无密码 `Archive(input)` 读不到条目，带密码构造 `Archive(input, "junrar")` 可列出 `file1.txt` 并读出 `file1`。
  - 回归：`tools/test_round131_file_browser_traversal_safety.py` 13/13、`tools/test_round_v38c_chenggu.py` 13/13、`tools/test_round_v38_settings.py` 23/23 通过；新增 `tools/test_round_v38d_github_components.py` 静态回归通过。
  - 增量编译 `:app:compileDebugKotlin --offline --max-workers=1` 通过；未执行全量打包，未真机/模拟器运行。

## 二十、日月天象与 TAR/XZ 解压组件（Round v38e）

- 按 1.1.4 依赖清单再接入 2 个纯 Java 开源组件：
  - `org.shredzone.commons:commons-suncalc:3.11`（Apache-2.0）：新增 `astronomy/AstronomyCalculator.kt`，本地计算当日日出日落、民用晨昏光、太阳方位/高度、月亮方位/高度、月相名称与照亮比例、渐盈/渐亏、下次月升月落以及后续新月/上弦/满月/下弦时间。天气页 `WeatherScreenV3.kt` 的「日出日落」「月相」卡片升级为「日月天象」，按当前城市坐标与时间接入民用晨昏光、太阳方位/高度、月相照亮比例、月升月落、月亮高度与后续主要月相时间；指南针页不承载该卡片。
  - `org.tukaani:xz:1.12`（0BSD）：配合既有 Apache Commons Compress，在 `FileBrowserTools.kt` 新增 `.tar`/`.tar.gz`/`.tgz`/`.tar.xz`/`.txz` 安全解压与单文件 `.gz`/`.xz` 解压；TAR 解压拒绝符号链接/硬链接，路径穿越校验、条目数/单文件/总量上限、协程取消与失败回滚保持一致。`FileBrowserScreen.kt` 的解压弹窗说明与解压目录命名同步适配复合后缀；`FileParser.kt` 新增 TAR、TAR.GZ、TAR.XZ 条目预览（最多 500 条）。
- 开源登记：`OpenSourceScreen.kt` 增加两个组件条目；`THIRD_PARTY_NOTICES.md` 增加 Round v38e 章节；源码许可写入 `licenses/SunCalc/`、`licenses/XzForJava/`，运行时副本写入 `app/src/main/assets/licenses/`。
- 验证：
  - 新增 `app/src/test/java/com/toolbox/allinone/astronomy/AstronomyXzTest.kt`，`:app:testDebugUnitTest --tests 'com.toolbox.allinone.astronomy.AstronomyXzTest' --tests 'com.toolbox.allinone.filetools.GithubPortLibrariesTest' --offline --max-workers=1` 共 10/10 通过：赣州固定时刻日出 07:00/日落 17:32/民用晨光 06:35/民用昏影 17:57、太阳方位 175° 南、月相上弦月/渐盈、后续满月 12-24；XZ 单流往返、TAR.XZ/TAR.GZ 条目读取、归档后缀识别。
  - `tools/test_round_v38e_astronomy_xz.py` 静态回归通过；既有 round131 文件浏览安全、v38 组件、v38c、v38d 回归重新运行通过。
  - 增量编译 `:app:compileDebugKotlin --offline --max-workers=1` 通过；未执行全量打包，未真机/模拟器运行。
- 布局修正（2026-12-18）：按要求将日月天象从指南针页迁移到天气页，直接使用当前天气城市坐标；同步更新静态检查断言。

## 二十一、中文拼音组件与日月天象位置修正（Round v38f）

- 按 1.1.4 依赖清单接入 `com.belerweb:pinyin4j:2.5.1`（BSD-2-Clause，纯 Java）：新增 `texttools/PinyinConverter.kt`，支持四种样式（全拼、数字声调、声调符号、首字母）、三种分隔方式（不分隔、空格、连字符）与大写开关；保留非中文字符与换行，多音字取字典首选读音。
- `ui/screens/TextToolsScreen.kt`：模式条新增「拼音」Tab，新增 `PinyinPanel`，含样式/分隔筛选、大写开关、生成按钮与说明；标题副标题同步更新。
- 布局修正：按用户要求将「日月天象」从指南针页移除并迁移到天气页 `WeatherScreenV3.kt`，使用当前天气城市坐标与时间，整合进「日出日落」「月相」两张既有卡片（太阳方位/高度、民用晨昏光、月相照亮比例/盈亏、月升月落、月亮高度、后续主要月相时间）。
- 开源登记：`OpenSourceScreen.kt` 增加 pinyin4j 条目；`THIRD_PARTY_NOTICES.md` 增加 Round v38f 章节；许可副本写入 `licenses/Pinyin4j/` 与 `app/src/main/assets/licenses/`。
- 验证：新增 `app/src/test/java/com/toolbox/allinone/texttools/PinyinConverterTest.kt`；`:app:testDebugUnitTest` 三组组件测试 14/14 通过（拼音 4、天文/XZ 5、既有组件 5）；`tools/test_round_v38f_pinyin.py` 37/37、`tools/test_round_v38e_astronomy_xz.py` 58/58 通过，文件安全 13/13、设置页 23/23、称骨 13/13、v38d 59/59 回归通过；最终离线增量编译 `:app:compileDebugKotlin --offline --max-workers=1` 通过；未全量打包，未真机/模拟器运行。

## 二十二、高级色彩空间组件（Round v38g）

- 按 1.1.4 依赖清单接入 `com.github.ajalt.colormath:colormath:3.7.0`（MIT，纯 Kotlin）：新增 `color/ColorSpaceConverter.kt`，将 RGB 转为 CIE Lab、LCH、OKLCH、XYZ 与 HCT，提供统一格式文本；输入通道钳制 0–255，无色相 NaN 归一为 0。
- `ui/screens/ColorScreen.kt`：颜色数值卡新增 Lab、LCH、OKLCH、XYZ、HCT 五行并支持点击复制，页脚说明同步更新。
- 开源登记：`OpenSourceScreen.kt` 增加 Colormath 条目；`THIRD_PARTY_NOTICES.md` 增加 Round v38g 章节；许可副本写入 `licenses/Colormath/` 与 `app/src/main/assets/licenses/`。
- 验证：新增 `app/src/test/java/com/toolbox/allinone/color/ColorSpaceConverterTest.kt`；`:app:testDebugUnitTest` 四组组件测试 17/17 通过（颜色 3、拼音 4、天文/XZ 5、既有组件 5）；`tools/test_round_v38g_colormath.py` 31/31 与既有静态回归通过；最终离线增量编译 `:app:compileDebugKotlin --offline --max-workers=1` 通过；未全量打包，未真机/模拟器运行。

## 二十三、IP 子网计算（Round v38h）

- 按 1.1.4 依赖清单接入 `com.github.seancfoley:ipaddress:5.6.2`（Apache-2.0，纯 Java）：新增 `network/IpSubnetCalculator.kt`，解析 IPv4/IPv6 地址与 CIDR/点分掩码，计算网络地址、广播地址、可用主机范围、子网掩码、反掩码、地址总数与可用主机数；IPv4 /31 按点对点保留 2 个可用地址、/32 为单主机，IPv6 不设广播地址；分类识别私有、环回、链路本地、组播、全球单播等类型。
- `ui/screens/NetworkDiagnosticsScreen.kt`：新增「IP 子网」标签页与 `IpSubnetPanel`，提供示例预设、错误提示、详情卡与一键复制；网络诊断、网速与接口等原入口描述同步更新。
- 开源登记：`OpenSourceScreen.kt` 增加 IPAddress 5.6.2 条目并修正 SunCalc 条目为天气页；`THIRD_PARTY_NOTICES.md` 增加 Round v38h 章节；许可副本写入 `licenses/IpAddress/` 与 `app/src/main/assets/licenses/`。
- 验证：新增 `app/src/test/java/com/toolbox/allinone/network/IpSubnetCalculatorTest.kt`，`:app:testDebugUnitTest` 五组组件测试 25/25 通过（子网 8、颜色 3、拼音 4、天文/XZ 5、既有组件 5）；`tools/test_round_v38h_ipaddress.py` 46/46 与既有静态回归通过；最终离线增量编译 `:app:compileDebugKotlin --offline --max-workers=1` 通过；未全量打包，未真机/模拟器运行。

## 二十四、图片扩展元数据（Round v38i）

- 按 1.1.4 依赖清单接入 `com.drewnoakes:metadata-extractor:2.22.0`（Apache-2.0，传递引入 `com.adobe.xmp:xmpcore:6.1.11`，BSD-3-Clause）：新增 `filetools/ImageMetadataExtractor.kt`，读取 EXIF、XMP、IPTC、ICC 与文件结构元数据，按 XMP/IPTC/ICC/EXIF/文件结构优先级排序，折叠空白、截断超长值（180 字），最多展示 80 项，并统计标签数与目录数。
- `filetools/ImageToolbox.kt`：`Details` 增加 `metadata` 字段；`readDetails` 最多读取 16 MiB 解析扩展元数据，解析失败静默降级，保持原有尺寸、EXIF 与 GPS 展示。
- `filetools/ImageToolboxScreen.kt`：「图片信息」新增扩展元数据摘要、检测格式、色彩空间、ICC 配置、来源标记与可展开明细，支持文本选择复制；入口描述同步更新。
- 开源登记：`OpenSourceScreen.kt` 增加 Metadata Extractor 与 XMPCore 条目；`THIRD_PARTY_NOTICES.md` 增加 Round v38i 章节；许可副本写入 `licenses/MetadataExtractor/`、`licenses/XmpCore/` 与 `app/src/main/assets/licenses/`。
- 验证：新增 `app/src/test/resources/metadata/sample.jpg`（EXIF + XMP + JPEG 注释）与 `sample.png`（多行/超长文本），新增 `ImageMetadataExtractorTest.kt`；`:app:testDebugUnitTest` 六组组件测试 28/28 通过（元数据 3、子网 8、颜色 3、拼音 4、天文/XZ 5、既有组件 5）；`tools/test_round_v38i_metadata.py` 58/58 与既有静态回归通过；最终离线增量编译 `:app:compileDebugKotlin --offline --max-workers=1` 通过；未全量打包，未真机/模拟器运行。

## 二十五、Brotli 解压（Round v38j）

- 按 1.1.4 依赖清单接入 `org.brotli:dec:0.1.2`（MIT，纯 Java）：`FileBrowserTools.kt` 新增 `.br` 单文件解压与 `.tar.br` 归档解压，复用 BrotliInputStream、现有解压量上限、条目数上限、路径穿越校验与失败回滚；`FileParser.kt` 的 TAR 预览增加 BROTLI 解压分支；`FileType.kt` 将 `.br` 识别为归档；`FileBrowserScreen.kt` 解压目录名去除 `.tar.br` 后缀，压缩包筛选、图标与提示同步支持。
- 开源登记：`OpenSourceScreen.kt` 增加 Brotli Decoder 0.1.2 条目；`THIRD_PARTY_NOTICES.md` 增加 Round v38j 章节；许可副本写入 `licenses/Brotli/` 与 `app/src/main/assets/licenses/`。
- 验证：新增 `app/src/test/resources/brotli/sample.txt.br` 与 `sample.tar.br`，新增 `BrotliDecodeTest.kt`；`:app:testDebugUnitTest` 七组组件测试 31/31 通过（Brotli 3、元数据 3、子网 8、颜色 3、拼音 4、天文/XZ 5、既有组件 5）；`tools/test_round_v38j_brotli.py` 36/36 与既有静态回归通过；最终离线增量编译 `:app:compileDebugKotlin --offline --max-workers=1` 通过；未全量打包，未真机/模拟器运行。

## 二十六、设置信息架构、命名主题色板与文件浏览器增强（Round v38k）

- 设置页信息架构重构（A+B）：`ui/screens/SettingsScreen.kt` 从单页 11 组改为 5 个一级分组（常用与外观、交互与提醒、工具与权限、数据与安全、系统与关于）；主题外观细节、天气、红外遥控、清理与重置、诊断与工具、关于与作者迁入 6 个可返回的二级子页，支持顶栏返回与系统 BackHandler。根页保留主题预览、主题风格、显示模式、配色方案、主题工作室、通知/自动化、天气设置入口、密钥保管箱与全局权限、数据备份导出导入、公告/开源/检查更新等高频入口；原有弹窗、导入确认、清除缓存、清空备忘录、恢复默认、更新检查逻辑全部保留并共用。
- 设置页视觉 Preference 化（B）：`SettingsSection` 改为主题色小标题 + 色条 + 摘要说明；`SettingsCard` 改为 18dp 圆角轻量描边表面（`surfaceContainerLow`），去掉重阴影；`SettingsItem`/`SettingsSwitch` 使用更大正文标题、最多两行摘要、36dp 圆角图标底托与右置 `QfSwitch`；`SettingsDivider` 按文字起点缩进 62dp 的细分隔线；新增 `SettingsSubpageHeader`。
- 命名主题色板（C）：`ui/theme/Theme.kt` 的 `ThemePresets` 扩展为 15 套命名标准配色 + 3 套低饱和柔和取色，新增 `ThemePaletteGroup`（标准配色/柔和取色），保留旧版 8 个配色 id 兼容历史偏好；新增 `ui/theme/ThemePalettePicker.kt` 三列圆角药丸色块选择器（选中白色圆形勾选 + 名称），接入设置页主题弹窗与 `ThemeStudioScreen`，自定义 HEX、方案保存、导入导出逻辑保持不变。
- 文件浏览器增强（D）：新增 `filetools/FileBrowserVisuals.kt`（10 类文件分类器、书签编解码与 50 条上限、底部留白循环与标签纯函数）。`FileBrowserScreen.kt` 的 `BrowserThumb` 改为统一圆角底托 + 彩色类型角标（图片保留 Coil 缩略图与加载/失败回落）；顶栏新增双栏/单栏切换（持久化 `dual_pane`）与单栏左右窗口切换手势按钮；底部操作栏上方新增「上滑或点击查看目录书签」拖拽条（`detectVerticalDragGestures`，上滑超过 24dp 触发）与 `ModalBottomSheet` 目录书签面板，支持收藏当前目录、点击跳转当前激活窗口、切到左/右窗口与移除书签，书签持久化到 `bookmarks_v1` 并校验目录可访问性；底部工具栏留白支持 0/8/16/24dp 循环调节并持久化 `bottom_toolbar_inset_dp`；原有双窗口复制/移动/压缩/解压安全约束保持不变。
- 测试与回归：新增 `app/src/test/java/com/toolbox/allinone/filetools/FileBrowserVisualsTest.kt`（类型分类、书签编解码/去重/上限、底边距循环）与 `ui/theme/ThemePaletteTest.kt`（18 套配色、旧 id 兼容、柔和取色低饱和）；新增 `tools/test_round_v38k_design_ui.py` 静态回归；更新 `test_round_v38_settings.py` 的五组信息架构断言；`test_round118_about_update_announcement.py`、`test_round131_file_browser_traversal_safety.py` 保持通过；离线增量编译 `:app:compileDebugKotlin --offline --max-workers=1` 通过；版本冻结 2.6 / 26；未全量打包，未真机/模拟器运行。

## 二十七、界面审阅 A 方案打磨（Round v38l）

- 自动化页顶栏遮挡（P0）：`automation/AutomationScreen.kt` 的 `LazyColumn` 应用 `Scaffold` 的 `padding`（`Modifier.fillMaxSize().padding(padding)`），列表顶部间距 4dp 调为 8dp，首屏 Hero 不再被顶栏裁切。
- 批处理页操作区重组（P0）：`filetools/BatchTaskScreen.kt` 将「保存模板」与「加入队列并执行」从同一 Row 改为 Column 内两个全宽按钮，窄屏不再挤掉保存模板；任务链改为全宽步骤卡（左侧 32dp 圆形执行序号/未选加号、中间标题与说明、右侧上移/下移箭头），选中卡使用主题色描边与浅底，删除原 `FilterChip` 任务链与重复的「执行顺序」清单，保留至少一个重命名步骤兜底。
- 长标题截断（P0）：`ui/theme/FeatureUi.kt` 的 `FeatureHero` 标题 `maxLines` 由 1 调为 2（保留省略号）；`filetools/FileToolsScreen.kt` 的 Hero 标题由「一个独立的文件与文档工作台」缩短为「文件与文档工作台」，单行完整显示。
- 全部工具工作台（P1）：`ui/screens/ToolsScreen.kt` 将横滑固定 250dp 卡片改为整卡 `HorizontalPager`（`pageSpacing = 10.dp`，卡片占满宽度）并新增居中的胶囊页码指示点；`ToolBundleCard` 改为接收 `modifier`，标签区由 `Row + weight` 改为 `FlowRow` 自然宽度排列最多 3 个入口，避免右侧内容被裁切。
- 网盘解析中英混排与繁体回落（P1）：`PanResolverScreen` 预览固定 `locale = "zh-rCN"`；同时发现 `feature-yunx` 只有 `values-b+zh+Hant` 而缺少 `values-b+zh+Hans`，导致 zh-CN 资源匹配落到繁体资源，补齐 14 个 `values-b+zh+Hans` 简体资源副本（保留 Hant），预览与简体系统均显示简体中文。
- 预览截帧修正：`ToolsListScreenshot` 预览内以 `LocalMotionEnabled provides false` 关闭入场动画，避免首帧分组标题透明造成的大留白误读；该调整只影响预览截图。
- 验证：新增 `tools/test_round_v38l_ui_polish.py` 静态回归 20/20 通过；`:app:compileDebugKotlin` 与 `:app:compileDebugScreenshotTestKotlin` 离线增量编译通过；`updateDebugScreenshotTest` 过滤重渲染 `ToolsListScreenshot`、`FileToolsScreenshot`、`PanResolverScreenshot`、`BatchTaskScreenshot`、`AutomationTourScreenshot` 共 5/5 通过，已覆盖 `界面设计图-v2.6/` 的 01/16/24/25/53 与 `索引.txt`；版本冻结 2.6 / 26；未重打 APK，未真机/模拟器运行。

## 二十八、天气页默认国内免 Key 数据源与预览注入（Round v38m）

- `weather/WeatherProviderSettings.kt`：默认 `provider` 由 `qweather` 改为 `caiyun`（国内免 Key 接口）；仅当旧版用户已保存和风 Key 且未主动选择国内接口时回退 `qweather`，保持历史配置可用。
- `weather/WeatherService.kt`：服务默认 `provider = "caiyun"`；新增国内天气 JSON 解析，覆盖实况、24 小时逐时、15 日逐日、空气质量与预警；无日出日落字段时由 `AstronomyCalculator` 本地计算兜底。
- `ui/screens/WeatherScreen.kt`：V3 页面新增 `previewData` 与 `previewStartItemIndex` 供截图/设计稿注入真实结构样例；国内接口无日出日落时使用本地天文结果。
- 测试与样本：新增 `app/src/test/java/com/toolbox/allinone/weather/PublicWeatherApiTest.kt`、`app/src/test/resources/weather/cyapi_weather_sample.json`、`cyapi_alert_sample.json` 与 `tools/test_round_v38m_weather_default.py`；单测 2/2、静态回归 12/12 通过。真实接口核验：Open-Meteo 实况/小时/15 日/AQI/地理编码与国内 weather/alert 接口均返回 200。
- 版本冻结 2.6 / 26；未全量打包，未真机/模拟器运行。

## 二十九、天气页视觉与图标系统重构（Round v38n）

- 统一卡片设计语言：`WeatherScreenV3.kt` 新增 `metricAccent` 配色表、`AccentGlyphBadge` 彩色渐变图标徽章、`WeatherCardContainerV3` 与 `WeatherTileCardV3`（26dp/22dp 大圆角、深蓝渐变实色底、顶部高光、彩色径向氛围光、渐变细边框），避免半透明透出背景装饰。
- 手绘天气图标系统：重写 `WeatherGlyphV3`（晴/夜/多云/阴/雨/雪/雷暴/雾），统一视口、渐变立体绘制；Hero 使用 142dp 图标舞台光环，小时预报 26dp、逐日 28dp，页面不再显示 emoji。`MetricGlyphV3` 扩充 hourly/calendar/map/sunrise/moon/life 六种自绘指标图标。
- 页面分区重做：Hero 换 38dp 圆形玻璃操作按钮、城市标题、主图标舞台、100sp 温度、体感/最高/最低玻璃胶囊与渐变温度区间条；实时提示卡、小时趋势（玻璃温度胶囊、右侧降水柱、修正 y 轴标签裁切与指示线穿字）、未来 7 天（今日高亮、降水概率胶囊、渐变分隔线、展开 15 天）、体感/湿度/能见度/紫外线/风向风力/气压/空气质量/日出日落/月相/生活指数/预警等卡片全部重绘；城市 chips 去掉固定宽度更紧凑；`skyGradient` 阴/云/雾改为深海军蓝系。
- 天气地图卡（`WeatherMapCardV3.kt`）：未加载状态由大黑框改为 142dp 紧凑省界轮廓预览 + 居中加载按钮与加载/错误态，整卡可点加载；顶部刷新按钮改 32dp 圆形玻璃底，图层胶囊加边框；已加载地图采用深蓝渐变圆角容器，页脚空态文案改为引导加载。
- 背景细节：夜间背景移除重复的大月亮绘制（主视觉已用手绘天气图标），仅保留星空与云层，避免滚动时从卡片缝隙露出残片。
- 截图与回归：`FeatureTourPart2ScreenshotTest.kt` 的 `WeatherLowerTourScreenshot` 高度调为 1980dp 以完整容纳全部数据卡；重新生成 `WeatherTourScreenshot` 与 `WeatherLowerTourScreenshot` 两张参考图并覆盖 `界面设计图-v2.6/50-天气.png`、新增 `50-天气数据卡.png`；新增 `tools/test_round_v38n_weather_redesign.py` 静态回归，并复跑 v38m 12/12、v38l 20/20、v38k 37/37。版本冻结 2.6 / 26；未重打 APK，未真机/模拟器运行。

## 三十、天气数据指标卡升级与真实卫星云图背景（Round v38o）

- 数据指标卡升级（`ui/screens/WeatherScreenV3.kt`）：
  - 新增通用 `MetricStatusPill`（圆点状态胶囊）与 `MetricScaleBar`（带舒适区间、渐变填充与发光游标的刻度条）。
  - `EnvMetricCardV3` 由“纯文字大数字”改为数据仪表卡：数值与单位分离排版（27sp 粗体数值 + 配色单位）、底部刻度条与舒适区间、状态胶囊与范围提示；体感（-10–40°C 映射，舒适 18–26°）、湿度（0–100%，舒适 40–65%）、能见度（0–30 km，按距离给“通透/良好/一般/较差”状态）。
  - `UvCardV3` 新增 `UvScaleBar` 分段色带（绿→黄→橙→红→紫，3/6/8 阈值刻度）、分级状态胶囊、数值“1 + UV”、底部 0–11 标尺；状态颜色随等级变化。
  - `PressureCardV3` 新增正常/偏高/偏低状态胶囊、重做 `GaugeV3`（外圈刻度、蓝→青→琥珀渐变进度弧、外发光与双层指针，81dp 仪表）。
  - `PollutantV3` 改为名称圆点 + 大数值 + μg/m³ 单位 + 迷你浓度条，四种污染物分别使用青/薄荷/琥珀/淡紫配色，并标注“μg/m³”表头。
- 真实动态卫星云图背景（新增 `weather/SatelliteCloudRepository.kt`）：
  - 数据使用 NASA GIBS 公开 WMS 服务提供的葵花卫星 13 波段洁净红外云图（Himawari_AHI_Band13_Clean_Infrared），免 Key、10 分钟一帧；实测当前日期 RainViewer 卫星通道已停用，因此不使用该来源。
  - 运行时按当前城市经纬度裁出 600×1200 竖屏区域，从当前时间前 30 分钟起向前探测可用时次（GIBS 约 40–70 分钟延迟，空时次返回约 1KB 空白 PNG），取最近两帧；对原始红外观测做像素转换（灰度亮部→柔白云、冷云顶→冰蓝、暗部透明）并做 4px 可分离盒式模糊，避免像素块；原始帧结束后回收 Bitmap，结果缓存 15 分钟，未命中时返回空列表回退程序化云层。
  - `WeatherBackdropV3` 接收 `cloudFrames`，以 `BlendMode.Screen` 铺云并叠加缓慢横向漂移；两帧按 7.6s 周期循环叠化。云层强度与色调随天气类型变化：晴 0.24、阴 0.42、雨 0.40、雷暴 0.46、雪 0.44、夜 0.30，并叠加对应的天气色调（晴暖金、阴青蓝、雨深青、雷暴靛紫、雪冰蓝、夜深蓝）；有真实云图时跳过重复的程序化云层，仅保留雨雪粒子、雷电、星星等天气特效，夜间星点绘制在云层之下。
  - 预览模式使用内置的两张真实卫星云图样本（`app/src/main/res/raw/weather_satellite_cloud_a.png` / `_b.png`，取自 2026-12-18T16:30Z / 16:20Z 赣州区域 GIBS 观测数据，已按同一算法转透明并模糊）；实际运行按城市经纬度实时拉取。
- 验证：新增 `tools/test_round_v38o_metrics_satellite.py` 22/22 通过；复跑 v38n 26/26、v38m 12/12、v38l 20/20、v38k 37/37 通过；`updateDebugScreenshotTest` 离线重渲染 `WeatherTourScreenshot`、`WeatherLowerTourScreenshot` 成功（BUILD SUCCESSFUL 4m56s），新图已覆盖 `界面设计图-v2.6/50-天气.png` 与 `50-天气数据卡.png` 并更新 `索引.txt`；实测 GIBS WMS 对赣州区域返回 200 且图像有效。版本冻结 2.6 / 26；未重打 APK；未真机实测运行时 GIBS 拉取耗时与弱网回退。

## 三十一、天气页风向风力罗盘指针重做（Round v38p）

- 重做 `WindCardV3` 指针与表盘（`ui/screens/WeatherScreenV3.kt`）：
  - 原“单块三角形实心箭头 + 8 根刻度”替换为 `WindCompassV3`：98dp 玻璃表盘、24 点外圈虚线轨、48 根细刻度（每 7.5°，主/次/细分三档）、北东南西四方位字（北高亮）、顶部高光弧与径向背光。
  - 指针改为双色叶片结构：浅色主叶片用三次贝塞尔曲线收尖，白→冰青→薄荷→深绿渐变并带中心脊线；对侧深色尾翼配薄荷描边；整体带投影与双层中心轴（柔光、深色轴心、薄荷描边环、白芯）。
  - 指针指向处新增外环高亮弧（发光底弧 + 渐变亮弧），保留最短路径弹簧旋转动画；风级升高时高亮弧仍跟随指针。
  - 卡片头部改为“风向风力 + 北风 · 9 km/h + 风级状态胶囊”，高风级（≥6 级转琥珀、≥8 级转橙红）胶囊随等级变色。
- 新增蒲福风级可视化：`windScaleFrom` 解析 `windScale` 文本（支持“1-2级”“12级+”，缺失时按 km/h 回退），`windForceName` 映射 0–12 级中文风名；`WindForceBarV3` 为 13 格分段条（0–12 级），按等级由薄荷→青→琥珀→橙红渐变点亮；风名与 `0–12` 量程分列条两侧，释放垂直空间给表盘。
- 迭代调整：先后修正表盘偏小、方位字贴环/压到风级条的问题，最终将风级条改为单行左右标签布局，表盘 98dp、方位字半径 1.40r、主指针尖端 0.80r，与刻度环、风级条均留出间距。
- 验证：新增 `tools/test_round_v38p_wind_compass.py` 18/18 通过；复跑 v38o 22/22、v38n 26/26、v38m 12/12、v38l 20/20、v38k 37/37 通过；`updateDebugScreenshotTest` 离线重渲染成功（BUILD SUCCESSFUL 2m35s），最新两张参考图已覆盖 `界面设计图-v2.6/50-天气.png`（3197409 bytes，e5ee5d5857e7）与 `50-天气数据卡.png`（3316107 bytes，868d5148459c）并同步 `索引.txt` 76 行（新增 `50-天气-风向风力特写.png`，254485 bytes，fba510f63674）。版本冻结 2.6 / 26；未重打 APK；未真机/模拟器运行，动态旋转效果仅通过静态北风样例验证外观。

## 三十二、天气页功能卡片左上角图标系统重做（Round v38q）

- 统一图标体系（`ui/screens/WeatherScreenV3.kt` 的 `MetricGlyphV3`）：所有卡片左上角图标改为“统一 0.07w 圆头描边 + 归一化 0–1 坐标 + 少细节大轮廓”的玻璃渐变图标，解决旧版图标风格不统一、细节糊成一片的问题。
- 逐项重做 13 种图标：
  - 体感：玻璃管 + 玻璃球双描边、暖色水银柱、球体高光、三档白色刻度；
  - 湿度：对称三次曲线水滴、三段蓝色渐变、内侧高光与底部反光弧；
  - 风向风力：替换旧双弧+圆点，改为三道流线（顶部与中部两道卷曲收尾、一道短流线加尾点）；
  - 气压：开口 260° 刻度弧 + 蓝色渐变量程弧 + 三处外刻度 + 渐变亮指针 + 双层轴心；
  - 能见度：去掉旧版“睫毛/天线”和实心椭圆，改为杏仁眼轮廓 + 径向渐变虹膜 + 深色瞳孔 + 单点高光；
  - 紫外线：改为 8 道对称日芒（四正方向长、四斜方向短）+ 暖色径向渐变日核 + 弧形高光；
  - 空气质量：紫色循环气流环 + 浅紫渐变叶片，加紫色主叶脉与叶柄，叶片可辨识；
  - 24 小时预报：渐变圆环 + 四刻度 + 双指针 + 亮色轴心；
  - 未来天气：圆角日历面板 + 双挂环 + 分隔线 + 2×3 日期点阵；
  - 天气地图：三折地图 + 白色定位针；
  - 日出日落：半日 + 五道扇形光芒 + 双层地平线；
  - 月相：布尔差集月牙 + 四角星芒星 + 伴星；
  - 生活指数：渐变叶片 + 主脉 + 两条侧脉。
- 徽章容器（`AccentGlyphBadge`）：底板改为三段斜向渐变（主题色 42%→16%→深蓝 28%）并叠加上半部白色高光；边框改为“白→主题色→主题色”的渐变描边；图标占比由 0.62 提升到 0.66，小尺寸更清晰。
- 验证：新增 `tools/test_round_v38q_metric_icons.py` 19/19 通过；复跑 v38p 18/18、v38o 22/22、v38n 26/26、v38m 12/12、v38l 20/20、v38k 37/37 通过；`updateDebugScreenshotTest` 离线重渲染成功（BUILD SUCCESSFUL 2m43s）；最新参考图已覆盖 `界面设计图-v2.6/50-天气.png`（3224596 bytes，c46900d3b891）、`50-天气数据卡.png`（3360223 bytes，35e75f2b1bd8）、特写 `50-天气-风向风力特写.png`（255759 bytes，6907ed9d1baf），新增 `50-天气-卡片图标特写.png`（235661 bytes，fb4d8c92c495），`索引.txt` 77 行。版本冻结 2.6 / 26；未重打 APK；未真机/模拟器运行。

## 三十三、天气页图标改为无框柔光 + 单色线性体系（Round v38r）

- 用户反馈 v38q“还是不好看”后彻底换向：不再给图标套圆角方形渐变底板，改为无边框径向柔光晕 + 主题色单色线性图标（`AccentHaloBadge` 取代方框底板）。
- `MetricGlyphV3` 全部 13 种图标重写为 24×24 网格、约 2.1u 圆头描边（`ln/ring/stroke/arc` 四个统一辅助），只用 `metricAccent(kind)` 单色，不再使用渐变填充：
  - 体感：单轮廓一体化温度计（管身与玻璃球圆弧拼接）+ 水银柱 + 两档外刻度；
  - 湿度：水滴单轮廓 + 内侧高光弧；
  - 能见度：杏仁眼轮廓 + 虹膜环 + 瞳孔实心点；
  - 气压：开口 260° 表盘弧 + 三处外刻度 + 指针 + 轴心点；
  - 风向风力：三条水平线 + 三处回卷；
  - 紫外线：日核圆环 + 淡填充 + 8 道对称日芒；
  - 空气质量：圆环 + 叶片轮廓 + 叶脉；
  - 24 小时：圆环 + 两针 + 轴心点；
  - 未来天气：圆角日历框 + 双挂环 + 分隔线 + 三点；
  - 天气地图：折叠地图 + 镂空定位针（布尔差集）；
  - 日出日落：地平线 + 半日弧 + 5 道扇形光芒；
  - 月相：布尔差集实心月牙 + 四角星芒 + 伴星点；
  - 生活指数：叶片轮廓 + 主脉 + 叶柄。
- 全页统一：`LifeIconV3` 8 类生活指数（穿衣/防晒/旅游/运动/钓鱼/洗车/过敏/感冒）+ 舒适度全部重写为同款 24 网格线性图标并改用柔光晕；实时提示卡去掉 Material 白色图标方框改为柔光晕 + `humidity`/`uv` 线性图标；预警卡去掉实心蓝方块改为 `WarningGlyphV3` 线性三角感叹号 + 柔光晕；移除全部 12dp 圆角方形图标底板。
- 验证：`tools/test_round_v38q_metric_icons.py` 更新为 27/27 通过；复跑 v38p 18/18、v38o 22/22、v38n 26/26、v38m 12/12、v38l 20/20、v38k 37/37 通过；`updateDebugScreenshotTest` 离线重渲染成功（BUILD SUCCESSFUL 2m44s）；`界面设计图-v2.6` 同步：`50-天气.png`（3226479 bytes，062fb72c25d7）、`50-天气数据卡.png`（3401772 bytes，79a5f33fba8a）、`50-天气-风向风力特写.png`（255228 bytes，9452dff6e629）、`50-天气-卡片图标特写.png`（1086416 bytes，89ea0c22f8fc，四卡头 + 生活指数 + 预警拼接）。版本冻结 2.6 / 26；未重打 APK；未真机/模拟器运行。

## 三十四、音乐界面 Voyage 全面增强（Round v39）

- 新建共享组件库 `media/MusicVoyageComponents.kt`：缺省封面艺术 `MusicVoyageCoverArt`（同种子稳定的暖调日轮/年轮/斜带/衬线首字）、无框柔光晕图标 `MusicVoyageHaloIcon`、编辑分区标题 `MusicVoyageSectionHeader`、统一歌曲行 `MusicVoyageTrackRow`（含收藏/下载菜单）、迷你播放器模型与 `MusicVoyageMiniPlayer`、黑胶舞台 `MusicVoyageVinylDisc`、叠层封套 `MusicVoyageAlbumSleeve`、玻璃控制岛 `MusicVoyageControlDeck`（进度+时间+播放模式/上一首/主播放/下一首/收藏）、操作坞 `MusicVoyageActionDock`（歌词/定时/队列/更多）、个人资料头 `MusicVoyageProfileHeader`、账簿统计 `MusicVoyageStatStrip`、分组入口 `MusicVoyageEntryGroup`、歌单卡 `MusicVoyagePlaylistCard`、空态 `MusicVoyageEmptyState`、主按钮 `MusicVoyagePrimaryButton`。
- 缺省封面与圆角：`SongCoverImage.kt` 在 Voyage 下无封面时用 `MusicVoyageCoverArt` 兜底替代灰紫占位块；新增 `corner: Dp = 10.dp` 参数；`LocalInspectionMode` 跳过封面网络协程，预览立即显示艺术封面。
- 发现页 `MusicVoyageUi.kt` / `MusicEditorialUi.kt` / `MusicDiscoverScreen.kt`：刊头升级为版次签（MORNING/EVENING/DAILY EDITION）+ 陶土竖线引语 + 纸面三栏账簿统计；Hero 196dp、左侧细金线、叠层纸衬/封套、右侧黑胶探头，封面 18dp 圆角并去掉底部叠字；PlaylistShelf 使用统一分区标题、封面编号角标与右下播放圆钮；LibraryStats 改单张纸面四栏账簿；DailyShelf/ChartShelf 统一分区标题与叠层封面；`SectionHeader`/`RankedSongRow`/`SongRow`/骨架屏的 Voyage 分支统一样式。分区标题不写死序号，避免板块动态顺序变化时编号错位。
- 迷你播放器 `MediaMiniPlayer.kt`：Voyage 分支改用 `MusicVoyageMiniPlayer`，保留横向滑动切歌（阈值 60dp）。
- 我的页 `MusicMineScreen.kt` / `MusicHomeScreen.kt`：Voyage 分支重做为资料卡、柔光晕统计（收藏/歌单/本地可点击，新增 `onOpenLocal` 去往本地 tab）、纸卡音源健康卡、两组入口（LIBRARY 音乐功能 / PREFERENCES 设置）；非 Voyage 路径保留。
- 歌单与收藏 `PlaylistScreen.kt` / `MusicCloudScreen.kt`：歌单列表新增 Voyage 分支（返回顶栏、分区标题、纸卡歌单、主按钮、空态）；收藏页改为收藏夹标题、播放全部主按钮、玻璃搜索框、空态与收藏行，歌单/收藏空态均用 `MusicVoyageEmptyState`。
- 播放页 `MediaPlayerScreen.kt`：AudioSection 黑胶盘/封套改用共享 `MusicVoyageVinylDisc`/`MusicVoyageAlbumSleeve`（原手势沿保留）；缺省封面且 Voyage 时用 `MusicVoyageCoverArt`，seed 改为 `歌曲标题|歌手`；控制区 Voyage 分支改为玻璃控制岛 + 四格操作坞。
- 预览脚手架 `MusicVoyageShowcaseScreenshotTest.kt`：由于 `MusicHomeScreen` 直接取 `AppContainer.media` 会初始化 ExoPlayer，在 layoutlib 中触发 `AudioCapabilities$Api23.isBluetoothConnected` NPE，改用共享组件与样例数据组装 6 张真实组件预览：音乐首页/播放页/我的/歌单/歌单空态/收藏。预览内用 `CompositionLocalProvider(LocalMotionEnabled provides false)` 抵消 `AnimatedItemVisibility` 首帧透明导致的歌单卡缺失；首页预览顺序对齐真实发现页（Masthead→Hero→频道胶囊→搜索→Daily→Charts→PlaylistShelf→热歌榜），播放页预览在 844dp 高度内垂直居中并统一封面 seed。
- 验证：`compileDebugKotlin compileDebugScreenshotTestKotlin` 离线成功；`updateDebugScreenshotTest --tests '*MusicVoyageShowcaseScreenshotTest*'` 成功生成 6 张参考图；新增 `tools/test_round_v39_music_voyage.py` 43/43 通过；图册 `界面设计图-v2.6` 新增并登记 `75-音乐首页.png`（1595448 bytes，83daf7419b19）、`76-音乐播放页.png`（1039551 bytes，39b57c4fcf9c）、`77-音乐我的.png`（676826 bytes，2e2692724e47）、`78-音乐歌单.png`（485587 bytes，21730c10a191）、`79-音乐歌单空态.png`（453884 bytes，bc00504c542d）、`80-音乐收藏.png`（481929 bytes，4ec68ea58538）。版本冻结 2.6 / 26；未重打 APK；未真机/模拟器运行，播放页手势、迷你条滑切与动画仅通过编译与静态检查，未做真机点按。

## 三十五、四套音乐主题信息排版统一（Round v40）

- 新增主题自适应令牌（`MusicVoyageComponents.kt`）：`musicUiInk / musicUiMuted / musicUiAccent / musicUiOnAccent / musicUiCard / musicUiLine / musicUiDisplayFamily`。暖纸主题继续使用 Voyage 纸面配色与衬线字体；原生、液态玻璃、iOS 继承各自 `MaterialTheme.colorScheme`，卡片底色保持透明约定，不把陶土红/米纸/衬线硬编码进其他主题。
- 共享组件主题化：`MusicVoyageSectionHeader`、`MusicVoyageMasthead`、`MusicVoyageHero`、`MusicVoyagePlaylistShelf`、`MusicDailyShelf`、`MusicChartShelf`、`MusicVoyageProfileHeader`、`MusicVoyageStatStrip`、`MusicVoyageEntryGroup`、`MusicVoyagePlaylistCard`、`MusicVoyageEmptyState`、`MusicVoyagePrimaryButton` 全部改为按主题分流视觉；非 Voyage 的 Hero 采用主题主色/第三色渐变与 onSurface 文本，歌单卡改用主题色图标，不再显示 Voyage 封面艺术与陶土红按钮。
- 发现页（`MusicDiscoverScreen.kt`）：去掉刊头/主推/榜单/歌单架的 Voyage 专属分支，所有主题统一顺序为 刊头（问候/引语/三项统计）→ Hero 主推（仅推荐频道）→ 频道胶囊 → 搜索与音源 → 每日推荐 → 排行榜横滑架 → 歌单架 → 热歌榜 → 新歌速递；纵向歌单列表只保留给“歌单”频道避免重复；非推荐频道同样显示刊头。
- 我的页（`MusicMineScreen.kt`）：删除旧的 Voyage/非 Voyage 双分支，所有主题统一为 资料卡 → 收藏/歌单/本地三格统计 → 音源健康 → “LIBRARY · 音乐功能 / 你的音乐”入口组 → “PREFERENCES · 设置 / 偏好与维护”入口组。
- 歌单页（`PlaylistScreen.kt`）：删除旧 `Scaffold` 分支，所有主题统一 顶栏（返回+本地歌单）→ 唱片册分区标题 → 歌单卡片列表 / 空态 → 新建歌单主按钮。
- 收藏页（`MusicCloudScreen.kt`）：删除 Voyage 双分支，所有主题统一 收藏夹引题+我的收藏大标题+数量说明+播放全部 → 搜索框 → 数量提示 → 卡片行；空收藏/无搜索结果统一使用 `MusicVoyageEmptyState`。
- 播放页（`MediaPlayerScreen.kt`）：核对无信息顺序差异，两套分支本就共用 封面舞台 → 标题/歌手/专辑 → 元信息胶囊 → 进度 → 播放控制/收藏 → 歌词/定时/队列/更多；仅控制区容器按主题分流，本轮未改。
- 预览与验证：新增 `MusicThemeConsistencyScreenshotTest.kt` 生成原生主题发现页与 iOS 主题我的/歌单两张非 Voyage 预览；原有 6 张 Voyage 预览重渲染保持观感一致。`compileDebugKotlin compileDebugScreenshotTestKotlin` 离线成功（`/home/user/qf_music_v40_compile3.log`）；`updateDebugScreenshotTest` 成功（`/home/user/qf_music_v40_shot1.log`）；新增 `tools/test_round_v40_theme_consistency.py` 51/51 通过，复跑 v39 43/43 通过。图册新增并登记 `81-原生主题-发现页排版.png`（599409 bytes，9dd04bf27322）、`82-iOS主题-我的歌单排版.png`（570562 bytes，d8c5ce1fe34d），`索引.txt` 85 行。版本冻结 2.6 / 26；未重打 APK；未真机/模拟器运行。

## 三十六、音乐平台账号中心头像/会员标识与登录账号取链（Round v41）

- 账号资料与会员标识（`media/MusicAccountRepository.kt`）：新增 `MusicAccountProfile`（userId/nickname/avatarUrl/vip/vipLabel/fetchedAt），独立缓存于 `qf_music_platform_profiles`，保存新登录态与退出登录时清理旧资料；`cachedProfile / refreshProfile（24h 缓存）/ forceRefreshProfile` 三级读取，网络失败回退缓存且不阻塞账号列表。网易云走 `/api/nuser/account/get` 解析头像、昵称及 `vipType`→“黑胶VIP”；B 站走 `https://api.bilibili.com/x/web-interface/nav` 解析 `face/uname/vipStatus`→“大会员”；QQ/酷我/酷狗/汽水仅在配置了可信桥接时尝试 `/api/v1/user/profile?source=`，未配置时回退品牌头像；头像 URL 统一转 HTTPS。
- 账号中心视觉（新增 `media/MusicAccountUi.kt`，重写 `MusicAccountCenterSheet.kt` 总览区）：六平台专属品牌色圆角字标（云/Q/酷/K/B/汽）替换通用 `MusicNote`/`CheckCircle`；登录后优先用 `AsyncImage` 显示平台真实头像（预览 `LocalInspectionMode` 跳过网络，用昵称首字模拟裁切），带品牌描边、已登录/会员星标角标；平台卡片展示昵称、VIP 徽标（如黑胶VIP/绿钻SVIP/大会员）及“账号取链 · 按账号会员权益”提示；头部用已登录平台头像堆叠替代泛用音符块；歌单页头部复用平台头像与 VIP 徽标；登录成功识别会员后更新提示，登录/登出清空 `MusicUrlCache` 让取链立即切换账号。主体兼容四套音乐主题令牌。
- 会员取链接入（`media/NcmDirectClient.kt`、`media/LxMusicResolver.kt`、`media/MusicPlaybackResolver.kt`、`media/MusicApiClient.kt`）：
  - 网易云：`get/postLinuxapi` 支持合并账号 Cookie，`songUrlGet` 无损使用 `encodeType=flac`；新增 `songUrlAccountOrGuest`，先账号 v1/linuxapi、再游客回退；`neteaseFallback`（直连与代理模式）优先使用本机账号取链，Cookie 不经过第三方代理。
  - QQ 音乐：`qqPlayUrl(songmid, quality, accountCookie)` 从 Cookie 提取真实 uin、携带 Cookie 头并声明对应音质 `filename`（M500/M800/F000），失败回退游客请求。
  - 播放解析器：当歌曲所属平台为 `wy`/`tx` 且已登录对应账号时，在匿名 JS 多源之前优先走“登录账号”原生取链（⓪层）；原生层与跨源回退同样携带账号 Cookie，并避免账号层失败后重复请求。
  - 账号歌单曲目：新增 `MusicApiClient.rememberAccountTrack` 按网易云/QQ 原生 ID 注册取链项；单曲播放、整单播放、批量下载优先走原生曲目，不再被二次搜索改写成匿名其它平台结果。
- 预览与验证：新增 `MusicAccountUiScreenshotTest.kt` 生成账号中心 Voyage 与原生两张预览；`compileDebugKotlin compileDebugScreenshotTestKotlin` 离线成功（`/home/user/qf_music_v41_compile1.log`）；`updateDebugScreenshotTest --tests '*MusicAccountUiScreenshotTest*'` 成功（`/home/user/qf_music_v41_shot3.log`）。新增 `tools/test_round_v41_account_membership.py` 46/46 通过，复跑 v39 43/43、v40 51/51 通过。图册新增并登记 `83-音乐账号中心.png`（531902 bytes，73fcb5d0b70f）、`84-音乐账号中心-原生主题.png`（290175 bytes，341f96783550），`索引.txt` 87 行。版本冻结 2.6 / 26；未重打 APK；未真机/模拟器运行，真实平台扫码登录、头像拉取与 VIP 曲目/无损音质未在真机实测。

## 三十七、文件快传视觉重做与已收文件分享/再发送闭环（Round v42）

- 传输结果模型扩展（`filetools/LanShareService.kt`）：`TransferResult` 新增 `savedUri`（接收落盘 MediaStore URI）、`sourceUri`（发送源 URI）、`mimeType`、`direction`（`received` / `sent`，默认 `received` 兼容旧调用）、`peerName`、`relativeFolder`、`timestamp` 字段；`DirectServer.Callbacks.onFileReceived` 同步扩展为 `(fileName, bytes, savedUri, mimeType, senderName, relativeFolder)`，由 `DirectServer` 传入校验后的保存 URI、MIME、发送方名与安全目录。接收成功消息改为“已接收并通过 SHA-256 校验”；发送成功逐文件记录源 URI/MIME/对端/目录；发送失败由原先的单条“发送任务”改为按文件逐条落历史并保留各自源 URI，可单独再发送。注意：`savedUri` 仅接收成功项非空、`sourceUri` 仅发送项非空。
- 新增文件动作工具 `filetools/TransferFileActions.kt`：`resolveMime` 对空白/`*/*`/`application/octet-stream` 按扩展名回退；`open` 使用 `ACTION_VIEW + setDataAndType + ClipData + FLAG_GRANT_READ_URI_PERMISSION`，`share` 使用 `ACTION_SEND + EXTRA_STREAM + ClipData + createChooser`；非 Activity Context 自动补 `NEW_TASK`；无查看应用/无权限访问分别转换为中文错误提示。
- 新增快传 UI 组件库 `filetools/FileShareUi.kt`（全部 `internal`，截图测试源集可直接引用）：
  - `ShareHeroCard`：浅紫渐变主卡，左侧设备互传图标、右侧 TLS 就绪胶囊、本机地址卡（可一键复制）、三项指标（附近设备/已接收项/传输通道）、状态行与“发现设备”按钮。
  - `ShareProtocolStrip`：TLS 1.2/1.3、分块校验、断点续传三枚能力胶囊 + 协议说明。
  - `ShareTabSelector`：发送/接收/记录分段胶囊，带文件数、记录数徽标与接收中状态点。
  - `ShareSectionCard`、`ShareHaloIcon`、`FileTypeBadge`（PDF/图片/视频/压缩包/音频/文档/安装包等分类图标与配色）、`ShareSelectedFileRow`、`ShareFolderSummaryRow`、`ShareEmptyHint`、`ShareDeviceRow`。
  - `ShareHistoryFilterRow`（全部/接收/发送/失败，胶囊短标签 + 计数，390dp 宽单行放得下）、`ShareHistoryRow`（文件徽标、方向/失败徽标、大小与时间、对端与保存位置、复制 Trace、打开/分享/再发送按钮）。
  - `ReceivedFileCard` 与 `ShareReceivePanel`：接收中心头部、自动接收/TLS 加密/服务在线胶囊、本机地址与 TLS 指纹复制、波浪接收进度、最近接收卡（打开/分享/再发送）、查看全部记录、协议自检与接收确认。
- 页面接线重做（`filetools/FileShareScreen.kt`）：发送页改为选择文件 + 附近设备多选 + 开始传输三段式；接收页接入最新接收卡与查看全部记录；记录页接入筛选、长按/按钮操作与清空确认框。新增 `openFile / shareFile / resendFile / clearHistory`；接收成功后 `receivedCount` 仅在成功时累加；选文件与选文件夹持久化读权限；重做 import 并修复 `Icons.FilterList` 需走 `Icons.Default.FilterList`。历史保留上限由 30 提到 `MAX_SHARE_HISTORY = 50`；`loadTransferHistory` 兼容旧版“已接收并校验：content://...”记录并抽取 `savedUri`、默认方向为 `received`，序列化全部新字段；清空记录二次确认且明确不删除已下载文件。
- 元数据性能与正确性：`ShareMeta` 增加 `mimeType`，`queryUriMeta` 统一在 IO 预取（`LaunchedEffect(files)` 与 `startSend` 的 `withContext(Dispatchers.IO)`），选中文件行只读 `metaMap` 占位不再在组合期逐次 `ContentResolver.getType/query`，避免滚动/勾选时主线程 IPC。
- 截图预览：新增 `app/src/screenshotTest/kotlin/com/toolbox/allinone/ui/preview/FileShareShowcaseScreenshotTest.kt`，用真实组件 + 样例状态生成发送页（390×1465dp）、接收页（390×1410dp）、传输记录（390×1010dp）三张预览；预览样例外层“15 个文件 · 172.0 MB”与 3 个文件 139.0 MB + 文件夹 33.0 MB 对齐，历史预览去掉误放在有记录列表末尾的空态卡。
- 视觉核对与打磨（按首轮渲染裁剪逐段检查）：修复记录筛选第四枚胶囊被卡片右缘裁切（改为 接收/发送 短标签后 4 枚完整单行）；“接收中心”副标题由两行缩为单行“监听局域网请求 · 自动存入下载目录”；文件夹摘要行由省略号截断改为“保留目录结构”完整显示；按内容实际末行重算三张预览高度，去掉多余底部留白。
- 公告：`core/AppVersion.kt` 顶部新增 `v2_6_file_share_2026_12_19`（标题“v2.6 更新：清风快传视觉与已收文件分享”，正文含三页视觉、打开/系统分享/再发送、历史筛选/清空 50 条、失败逐文件记录与元数据预取说明），旧公告 ID 与 `ANNOUNCEMENT_ID` 保持不变；版本冻结 `2.6 / 26`。
- 验证：`compileDebugKotlin compileDebugScreenshotTestKotlin` 离线成功（`/home/user/qf_transfer_v42_compile_final.log`，1m42s）；`updateDebugScreenshotTest --tests '*FileShareShowcaseScreenshotTest*'` 成功（`/home/user/qf_transfer_v42_compile_shot3.log`）；新增 `tools/test_round_v42_transfer_share.py` 53/53 通过；更新 `tools/test_round_v37_ui_deps.py` 将波浪进度归属指向 `FileShareUi.kt` 后 29/29 通过；复跑 v41 48/48、v40 51/51、v39 43/43、Round130 45/45、v26 15/15 全部通过；`./gradlew --stop` 已停止 daemon。图册新增并登记 `85-清风快传-发送页.png`（531764 bytes，2e210e0050eb）、`86-清风快传-接收页.png`（527403 bytes，5b2be1af7db2）、`87-清风快传-传输记录.png`（231605 bytes，914f41036dde），`索引.txt` 90 行。未重打 APK；未真机/模拟器运行，打开外部应用、系统分享面板与真实文件 URI 授权仅通过编译与静态检查，未做真机点按。

## 三十八、云枢只读分享同步新版前端（2026-12-19，E20–E83）

- 背景：`/home/user/yunshu/index.html` 于 19:30 更新至 1,666,825 bytes / 26,301 行（sha256 `ef7babfd13a190ed6792cfa43f0c8564d4c3e9c7dffc1e3f69abde3548b04492`，较旧内置资产 577,562 bytes 多出 E20–E83 前端能力，云枢侧 CHANGELOG 记录到 E82，E83 为新增界面动效层）。已用 `install -m 644` 同步到 `app/src/main/assets/cloudshare/index.html`，两份文件 hash 一致。
- 只读注入层（`filetools/cloudlan/YunshuShareWebPage.kt`）：更新文件说明（约 1.59 MB、E20–E83）；扩展隐藏清单覆盖新建/上传/移动/删除/重命名/分享/标签/版本/回收站/多视图/传输队列与 E30 队列浮钮（`#e30DownloadToggle/#e30DownloadPanel`）；`display:none!important` 清掉抽屉中的共享/标签/版本/活动区块；捕获阶段拦截写操作点击并 toast「只读分享仅支持浏览与下载」，拦截 Delete/Backspace/F2/Ctrl+V/X 与拖放/粘贴；捕获阶段阻断 `#list .row` 触摸左滑删除/右滑收藏，普通点按仍进详情。
- 恢复直接下载：新版 E30 在加载时把 `e10Download/e11Download` 改写为 `POST /downloads` 后台下载队列任务；只读分享无队列，注入层在 `load` 后（并 1.2 秒兜底）重新覆盖两个全局下载函数，单文件走 `<a download>` 直链 `/files/<id>/content?download=1&t=<token>`，批量下载按 350ms 间隔逐个文件直链下载并 toast 数量，文件夹下载 toast「只读分享不支持文件夹打包下载，请进入文件夹逐个下载」，不再发起 `/downloads` 请求。
- 只读服务端（`filetools/cloudlan/CloudLanShareService.kt`）：`files` JSON 的 `shared` 由 boolean 改为数组（新版调用 `x.shared?.includes('我')`）；新增 `/files/:id/content` 对 `download=1|true` 按附件下载（其余 inline），`/files/:id/preview` 返回真实 JSON（媒体 `previewKind:media` + `contentUrl`，文本/代码/CSV/JSON/XML/Markdown 最多 64 KB 返回 `previewKind:text`，其余 `previewKind:other`）；新增 `/search`（按名称不区分大小写过滤，支持 limit 1–200 / offset，返回 `{results,total,offset,limit,hasMore}`）；`/sw.js` 返回无拦截 no-op Service Worker，消除新版无条件注册的 404 与 E69 `lastError`；`/files/:id/versions` 返回 `enabled:false` 的合法空结构，避免 E62 版本观察器 404 死循环；`/files/:id/zip` 返回 501 只读提示；`/downloads` POST、`/zip` POST 仍 501，其他非 GET/HEAD 仍 405；补齐 `/tags`、`/shares`、`/auth/announcements`、`/trash`、`/approvals` 空结构路由。
- 公告：`core/AppVersion.kt` 顶部新增 `v2_6_yunshu_share_2026_12_19`（标题「v2.6 更新：云枢只读分享同步新版前端」）并置顶，说明同步 E20–E83、旧写入口已隐藏、新增搜索/详情预览/单文件与批量直链下载、文件夹暂不支持打包下载；版本号仍 2.6 / 26，`ANNOUNCEMENT_ID` 不变。
- 验证：新增 `tools/test_round_v43_yunshu_share_html.py` 39/39 通过（`/home/user/test_round_v43_yunshu_share_html.out`）；离线 `compileDebugKotlin compileDebugScreenshotTestKotlin` 成功（1m48s，`/home/user/qf_yunshu_html_compile2.log`，exit 0）；复跑 v42 53/53、v41 48/48、v40 51/51、v39 43/43 全通过；Playwright 两视口（390 移动、1024 桌面）与交互探针 `qf_yunshu_share_probe3.py`（`/home/user/qf_yunshu_probe3b.log`）：0 console error、0 page error、0 404/401/405；抽屉文本/图片真实预览、搜索高亮结果、文件夹进入、网格视图 4 项、侧栏仅「我的文件」、右键仅预览/下载/查看详情、选择栏仅下载/取消、触摸左滑后 DB 仍 5 项未删除且点按打开详情、桌面无传输队列浮钮；下载实测 `note.txt` 直链 `…/files/f4/content?download=1&t=tok-demo-123`，无失败、无多余 POST；`/downloads` 无请求、`/files/f4/versions` 无重复 404 重试。图册新增 `88-云枢只读分享-首页.png`（344527 bytes，d6469f495283）、`89-云枢只读分享-文件详情.png`（343086 bytes，47e9ffe2b827），`索引.txt` 92 行；`./gradlew --stop` 已停止 daemon。未重打 APK，未在真机 WebView 运行；桌面 1024 下 notice 副标题与标题同行显示，移动 390 正常换行。

## 三十九、清风影厅影视模块视觉重做（Round v44）

- 新建影视视觉系统 `media/onlinecinema/CinemaHallUi.kt`（独立于视频中心的暖调放映单）：`cinemaColorScheme(isDark)` 暗色琥珀金 `#E8B56C` / 墨底 `#100E0C` / 卡面 `#1A1612`，亮色铜金 `#9A5F12` / 米纸 `#F4EEE4` / 象牙卡 `#FFFBF4`；`CinemaHallMasthead` 墨色渐变胶片主卡（上下胶片齿孔 + 放映机光束 + 片盘标记 + 日期 + 三枚带计数票根页签：片库/直播/收藏）；`CinemaSearchField` 搜索条、`CinemaCategoryRail`/`CinemaFilterChip` 胶囊分类、`CinemaPosterArtwork` 四套配色兜底海报（衬线片名、齿孔、`QINGFENG ARCHIVE` 字标、`LocalInspectionMode` 跳过封面网络）、`CinemaFeaturedCard`「本周放映」大卡、`CinemaFilmCard` 两列新海报（左上公版徽标、右上 40dp 书签、右下 38dp 金色播放）、`CinemaSectionHeader`、`CinemaNoticeBar`、`CinemaErrorCard`、`CinemaLoadMoreButton`、`CinemaSkeletonGrid`、`CinemaLiveConsole`、`CinemaPlaylistStrip`、`CinemaCollectionTabs`、`CinemaChannelCard`（序号 + 46dp 首字兜底台标 + 线路/线路数 + 健康测速胶囊 + 节目时段/进度/下一档 + 收藏/播放）、`CinemaHealthChip`、`CinemaFilmDetailContent`。
- 重写 `OnlineCinemaScreen.kt` 界面层（片库加载、播放、导入、EPG、巡检、收藏逻辑函数原样保留）：整页包裹 `MaterialTheme(colorScheme = cinemaColorScheme(LocalThemeDark.current))`；独立顶栏改「清风影厅」并保留刷新（刷新追加 `loadFilms(true)`）；`CinemaHallTab` 替换旧 `CinemaTab`，删除旧 `FilmCard`/`ChannelRow`/`formatEpgClock`；片库改为主卡 → 搜索 → 分类 → 本周放映大卡 → 分区标题 → 两列海报 → 加载更多 → 公版提示；直播改为可折叠控制台（链接导入/粘贴 M3U/本地文件 + 默认收起的「节目单与巡检」面板，内含 EPG 地址与巡检）→ 片单横条 → 搜索 → 可收藏/可用/分组筛选 → 频道卡；收藏页用 `CinemaCollectionTabs` 做「影片 N / 频道 N」分段切换；影片点击打开 `ModalBottomSheet` 详情弹层（海报、标题、年份/来源、公版徽标、开始放映、加入片单、简介、许可与来源外链、返回片库）；空态复用 `QfEmptyPanel`，状态/错误改用新提示条与错误卡。
- 视觉核对与修正：影片卡左上「公版」胶囊与兜底海报的 `QINGFENG ARCHIVE` 字标叠字 → `CinemaPosterArtwork/CinemaPosterBox` 增加 `showBrand`，影片卡传 `false`（主卡与详情保留字标）；海报下方标题原 `heightIn(min = 34.dp)` 单行时留怪空隙 → 改单行省略 + 紧凑间距；频道卡“暂无节目单 · 展开上方「节目单与巡检」可加载 XMLTV”单行被播放键挤成省略号 → 缩为“暂无节目单 · 可在上方加载 EPG”；`Icons.Default.ArrowForward/PlaylistPlay/ArrowBack` 改用 `Icons.AutoMirrored.Filled.*` 并补显式 import 消除废弃警告。
- 嵌入顶栏与公告：`VideoCenterScreen.kt` 的 `VideoTab.CINEMA` 顶栏标题改「影视」，副标题改「公版片库、IPTV 直播与放映收藏」；`core/AppVersion.kt` 顶部新增 `v2_6_cinema_hall_2026_12_19`（标题「v2.6 更新：清风影厅影视界面重做」），说明三页视觉、详情弹层与说明「仅调整界面与信息层级，播放逻辑保持不变」；版本号仍 `2.6 / 26`，`ANNOUNCEMENT_ID` 与旧公告不变。
- 预览脚手架与 layoutlib 踩坑：新增 `CinemaShowcaseScreenshotTest.kt` 6 张（片库 1360dp、直播 1120dp、收藏 700dp、影片详情 610dp、暗色片库 830dp、片库加载 880dp），`ToolboxTheme + MaterialTheme(cinemaColorScheme(false/true))` 包真实组件、不初始化 AppContainer；遇到 `BasicTextField` 在 layoutlib 渲染 10s 超时 → 搜索框在 `LocalInspectionMode` 改渲染占位文本；影片详情 `verticalScroll` 嵌套外层滚动报无限高度 → 详情预览单独用固定有界容器；多 Gradle daemon 同时存活打满 4GB 内存导致编译卡住 → 清掉遗留 daemon 后重跑；按实际内容测高裁剪六张预览（去底部大留白、补回被裁的第三张频道卡），直播样例“只看可用”图标改为与实际一致的 `NetworkCheck`。
- 验证：`updateDebugScreenshotTest --tests '*CinemaShowcaseScreenshotTest*'` 6/6 成功（`/home/user/qf_cinema_shot6.log`，BUILD SUCCESSFUL 1m46s，含 `compileDebugKotlin` 与 `compileDebugScreenshotTestKotlin` 离线编译）；新增 `tools/test_round_v44_cinema_design.py` 62/62 通过；复跑 v43 39/39、v42 53/53、v37 UI 依赖 29/29、Round133 视频离线下载 16/16 通过；旧 `test_round51_video_navigation.py` 3/6（全屏工作区转场断言，与本轮影视文件无关，未改）。图册新增并登记 `90-清风影厅-片库.png`（1240902 bytes，574417001330）、`91-清风影厅-直播.png`（480981 bytes，baee07b31dc3）、`92-清风影厅-收藏.png`（611891 bytes，5bf088fe5a0b）、`93-清风影厅-影片详情.png`（188365 bytes，36ee4793c47f）、`94-清风影厅-暗色片库.png`（841517 bytes，cb6bde75b817）、`95-清风影厅-片库加载.png`（297476 bytes，c1c297fe0310），`索引.txt` 98 行；清理旧 hash 参考图；`./gradlew --stop` 已停止 daemon。未重打 APK，未真机/模拟器运行，ModalBottomSheet 返回栈、真实海报加载、视频播放与外链跳转仅通过编译与静态检查，未做真机点按。

## 四十、清风影厅流媒体版式（Round v45）

- 背景与方案：用户要求影视模块“和市面上的视频软件一样设计”。GitHub 调研 FongMi/TV（11,167★，GPL-3.0）、NewTV2（205★，GPL-3.0）、mytv-android（3,490★，AGPL-3.0）、CloudStream（11,670★，GPL-3.0）、AFinity（292★，GPL-3.0）、墨映 moying-android（9★，MIT）等后确认：没有可免改现有 Internet Archive 公版 + M3U/EPG 数据层且许可证宽松的现成项目；采用方案 A，自写流媒体视觉层，借鉴墨映的「频道 Tab + 编辑推荐 Hero + 横向滑动架 + 3 列海报」、AFinity 的 Hero 与横滑信息流、NewTV2 的片库密度，不引入 GPL/AGPL 代码，保留现有 Repository/Store/Player 与全部导入播放逻辑。
- 重写 `media/onlinecinema/CinemaHallUi.kt`（v44 暖金放映单 → 深夜蓝流媒体）：`cinemaColorScheme(isDark)` 暗色 primary `#6EA8FF` / background `#070B12` / surface `#111827`，亮色 primary `#2563EB` / background `#F4F6FB` / surface `#FFFFFF`；`CinemaHallTab` 收敛为 推荐/直播/收藏，新增 `CinemaChannel` 七频道（推荐/电影/剧集/动画/纪录片/直播/收藏，映射 `CinemaCategory`）；`CinemaHallMasthead` 改蓝色渐变播放标 + 清风影厅 + 公版·CC 胶囊 + 日期/数量副标题 + 横滑频道文字 Tab（选中主题色加粗与 18dp 下划线），删除 `CinemaCategoryRail`；`CinemaSearchField` 胶囊搜索条与圆形搜索按钮（保留 `LocalInspectionMode` 占位分支避开 layoutlib 输入框超时）；`CinemaPosterArtwork` 改四套冷色抽象渐变 + 光晕圆环 + 斜光带 + 半透明播放三角 + `QINGFENG CINEMA` 字标，删除胶片齿孔/衬线与暖棕；`CinemaFeaturedCard` 改 16:10 满宽 Hero（底图 + 黑色渐变、编辑推荐玻璃胶囊、24sp 标题/元信息/单行简介、白色立即播放胶囊、玻璃收藏圆钮、详情胶囊与 resolving 遮罩）；`CinemaFilmCard` 改 2:3 圆角 14dp 海报（左上公版徽标、右上 36dp 收藏圆钮、右下 30dp 主题色播放圆钮、底部渐变，下方单行标题与年份/公版 CC）；新增 `CinemaFilmRail` 108dp 横滑热门推荐架、`CinemaHeroSkeleton`；`CinemaSectionHeader` 改 17sp 标题 + 10.5sp 副标题 + 右侧主题色动作；`CinemaNoticeBar`/`CinemaErrorCard`/`CinemaLoadMoreButton` 改圆角 50/16 与蓝调；`CinemaSkeletonGrid` 改 3 列 9 格；`CinemaLiveConsole` 保留参数与 EPG/巡检折叠面板，头部改 `primary→secondary` 蓝青渐变（直播中心、片单/频道数、M3U 标签、链接导入/粘贴 M3U/本地文件、节目单与巡检折叠条）；`CinemaPlaylistStrip`/`CinemaCollectionTabs`/`CinemaChannelCard`/`CinemaHealthChip` 沿用签名改蓝青视觉与绿色 `#34D399` 可用状态；`CinemaFilmDetailContent` 改 236dp 顶部大图（公版/CC 授权角标、左下 64dp 小海报、22sp 标题）+ 立即播放主按钮 + 46dp 收藏圆钮 + 剧情简介 + 圆角许可与来源卡（查看许可来源 ↗）+ 返回片库。
- 接线 `media/onlinecinema/OnlineCinemaScreen.kt`：`selectedTab` 改为 `selectedChannelName` + 派生 `selectedChannel/tab`；新增 `selectChannel`（更新分类并按需 `loadFilms(true)`）与 `toggleFavoriteFilm`；`loadFilms` 增加 `filmRequestId` 序号并在重置时允许覆盖旧请求，避免切分类时旧响应串联；片库页改为 刊头 → 搜索 → 错误/加载骨架（Hero 骨架 + 9 格）→ 编辑推荐 Hero → 仅推荐频道显示「热门推荐」横滑架 → 「为你推荐 / X片库」3 列海报网格（`chunked(3)` + 不足补位）→ 加载更多 → 公版提示；收藏影片网格同步改 3 列；空态按钮改为 `selectChannel(...)`；直播控制台、片单导入/删除、EPG、巡检、播放器、详情 `ModalBottomSheet` 与刷新逻辑保持不动；`VideoCenterScreen.kt` 嵌入顶栏文案不变。
- 预览与踩坑：重写 `CinemaShowcaseScreenshotTest.kt` 6 张（片库 1329dp、直播 990dp、收藏 714dp、影片详情 672dp、暗色片库 947dp、片库加载 1104dp），新增 7 部样例影片/EPG 节目/健康状态样例，预览用 `CinemaChannel` 新枚举并覆盖 `CinemaFilmRail` 与 `CinemaHeroSkeleton`；首轮 6 张 4m39s（含主源码与截图源编译），随后按实测内容底边两次收紧高度，最终底部留白均为 15.6–16dp（片库补出公版提示、直播补全第三张频道卡、收藏补全第二行文字、加载补出「正在加载片库…」、详情保留 16dp 外边距）；参考目录只保留最终 6 个 hash 文件。
- 公告与版本：`core/AppVersion.kt` 顶部新增 `v2_6_cinema_streaming_2026_12_19`（「v2.6 更新：清风影厅流媒体版式」）并排在 v44 公告之前，说明频道导航、Hero + 横滑 + 3 列海报、直播渐变控制台、冷色兜底海报与「播放逻辑保持不变」；版本号仍为 2.6 / 26，`ANNOUNCEMENT_ID` 与历史公告不变。
- 验证：`updateDebugScreenshotTest --tests '*CinemaShowcaseScreenshotTest*'` 成功 6/6（最终 `/home/user/qf_cinema_v45_shot3.log`，BUILD SUCCESSFUL 1m46s；首轮 `/home/user/qf_cinema_v45_shot.log` 含完整离线编译）；新增 `tools/test_round_v45_cinema_streaming.py` 74/74 通过（`/home/user/test_round_v45_cinema_streaming.out`）；最终 `compileDebugKotlin compileDebugScreenshotTestKotlin` 离线成功（`/home/user/qf_cinema_v45_compile_final.log`）；`./gradlew --stop` 已停止 daemon。图册 `界面设计图-v2.6` 用 v45 新图替换 `90-清风影厅-片库.png`（1317321 bytes，f3f15dbdd89c）、`91-清风影厅-直播.png`（430986 bytes，d8c15e5bb978）、`92-清风影厅-收藏.png`（539929 bytes，8c1e2b4bd2ad）、`93-清风影厅-影片详情.png`（427417 bytes，8b7b82ffcf7f）、`94-清风影厅-暗色片库.png`（975714 bytes，88a4666e3ad8）、`95-清风影厅-片库加载.png`（178157 bytes，0067583b992a），`索引.txt` 保持 98 行。旧 `tools/test_round_v44_cinema_design.py` 针对已被替换的暖金放映单，作为历史断言未改也未复跑。未重打 APK，未真机/模拟器运行；真实公版海报加载、视频播放、外链跳转、频道切换时真实网络请求与 EPG/巡检仅通过编译和静态检查，未做真机点按。

## 四十一、清风影厅横屏视频风（Round v46）

- 反馈与定位：用户看 v45 截图后指出“怎么看上去就像书籍一样”。复盘确认书本感来自：3 列 2:3 竖海报 + 兜底海报把大号书名/档案字标烘进封面 + Hero 仅为 16:10 文字渐变横幅 + 详情左侧 64dp 竖向小海报/右侧书名排版 + 缺少视频缩略图与播放圆钮。本轮改为横屏视频风（保留 v45 深夜蓝/电光蓝色板、七频道与全部业务逻辑）。
- 兜底视觉重写（`CinemaHallUi.kt`）：`CinemaPosterArtwork` 去掉 `QINGFENG\nCINEMA` 双行档案字标与大号书名/「公版典藏」排版，默认 `showBrand=false, showTitle=false`；四套配色改为（深空青/靛紫/墨青/玫红）+ 暖色太阳，`Canvas` 绘制太阳光晕、薄雾横带、远山、水面高光反射、城市天际线剪影、随机窗灯与镜头暗角，按片名 hash 变化太阳位置与山峰偏移，作为 16:9 电影场景缩略图；`CinemaPosterBox` 默认不再叠加品牌/标题，真机有真实海报仍用 `AsyncImage` 覆盖。
- 影片组件改横屏：`CinemaFeaturedCard` 改 16:9 播放器舞台（编辑推荐左上、34dp 收藏右上、底部单行 21sp 片名/元信息/单行简介、白色「立即播放」与玻璃「详情」、保留取片源 loading 遮罩）；`CinemaFilmCard` 由 2:3 竖海报改 16:9 视频缩略图（左上公版、右上 32dp 收藏、右下 28dp 白色播放圆钮、底部渐变）；新增 `CinemaVideoCard` 横屏卡（居中 36dp 播放圆钮 + 左上公版 + 右上 28dp 收藏 + 底部片名/元信息），`CinemaFilmRail` 改 224dp 宽横滑视频卡；`CinemaSkeletonGrid` 改 2 列 16:9（默认 6 格），`CinemaHeroSkeleton` 改 16:9 并带居中播放占位与底部条/按钮占位。
- 详情页改播放器舞台：`CinemaFilmDetailContent` 顶部由 236dp 大图 + 64dp 小竖海报改 16:9 横屏舞台（左上「公版 / CC 授权」、居中 54dp 播放圆钮/取片源 spinner、左下「正片 · 公版片源」）；去掉 64dp 竖向小海报与图上书名叠层，片名 22sp 与「年份 · 来源 · 公版 / CC」移到舞台下方；新增「正片 / 公版片源 / CC 授权 / 在线播放」视频标签行，保留立即播放、46dp 收藏、剧情简介、许可与来源卡（查看许可来源 ↗）与返回片库。
- 页面接线（`OnlineCinemaScreen.kt`）：片库与收藏影片网格由 `chunked(3)` 改 `chunked(2)`（不足补 `Spacer(weight(1f))`），加载骨架 `CinemaSkeletonGrid(count = 6)`；v45 的七频道、`selectChannel`、`filmRequestId`、直播导入、EPG、巡检、ModalBottomSheet 与播放逻辑全部保留。
- 预览与裁剪：`CinemaShowcaseScreenshotTest.kt` 6 张同步改横屏样例，片库预览修正为两行两列（首版误把 4 部片放进同一 `filmRow` 呈 4 列，实际页面按 2 列 chunk）；首轮 4m39s 含编译，二次重渲染 1m46s 修正预览与高度，最终片库 1095dp（补入底部版权提示）、直播 990dp、收藏 572dp、详情 677dp、暗色片库 769dp、片库加载 852dp（底部留白 15–16dp，详情底部外边距 8dp 由预览有界容器决定）；参考目录只保留最终 6 个 hash 文件。
- 公告：`core/AppVersion.kt` 顶部新增 `v2_6_cinema_video_feel_2026_12_19`（「v2.6 更新：清风影厅横屏视频风」），排在 v45 流媒体公告之前，说明 16:9 Hero、224dp 横屏视频卡、场景缩略图、2 列视频网格与播放器舞台，保留「播放逻辑保持不变」；版本冻结 2.6 / 26，历史公告与 `ANNOUNCEMENT_ID` 不变。
- 验证：`updateDebugScreenshotTest --tests '*CinemaShowcaseScreenshotTest*'` 最终 6/6 成功（`/home/user/qf_cinema_v46_shot4.log`，BUILD SUCCESSFUL 3m34s；首轮 `/home/user/qf_cinema_v46_shot.log` 含完整离线编译）；新增 `tools/test_round_v46_cinema_video_feel.py` 全部通过（`/home/user/test_round_v46_cinema_video_feel.out`）；最终 `compileDebugKotlin compileDebugScreenshotTestKotlin` 离线成功（`/home/user/qf_cinema_v46_compile_final.log`）；`./gradlew --stop` 已停止 daemon。图册替换 `90-清风影厅-片库.png`（403391 bytes，4824e743795a）、`91-清风影厅-直播.png`（430286 bytes，9636fdfe685b）、`92-清风影厅-收藏.png`（179155 bytes，d206d247d478）、`93-清风影厅-影片详情.png`（163572 bytes，9ad8933a6611）、`94-清风影厅-暗色片库.png`（302826 bytes，4ae9d5bd5580）、`95-清风影厅-片库加载.png`（155370 bytes，b083521c71df），`索引.txt` 98 行。旧 `test_round_v45_cinema_streaming.py` 中 2:3/3 列/108dp 等断言已被本轮横屏设计取代，保留为历史记录不再复跑。未重打 APK，未真机/模拟器运行。

## 四十二、清风影厅场景插画 2.0 与更多推荐（Round v47）

- 背景与定位：用户看 v46 后要求“继续增强 UI 设计”。复盘 v46 两处短板：① 兜底缩略图几乎都是同一套「远山 + 太阳 + 天际线」，片库多部片排在一起显重复；② 详情弹层只有单部影片信息，缺少主流视频软件常见的「更多推荐」横滑架，详情页偏静态。本轮做视觉与推荐增强，不改数据层与播放逻辑。
- 场景插画 2.0（`CinemaHallUi.kt`）：`CinemaPosterArtwork` 由单套构图升级为六类电影画面——山湖暮色（太阳、三层远山、湖面倒影、松林剪影）、都会夜景（探照光柱、楼群、随机窗灯、月光）、海上日出（低垂太阳、海平线波光、帆船剪影）、沙丘弯月（弯月、金字塔远景、三层流线沙丘）、海岸灯塔（旋转光束、条纹灯塔、松林、夜海）、星环行星（星云、带环行星、卫星、星点）；色板扩为六套（深空青 / 靛紫 / 墨绿 / 绯红 / 沙棕 / 深海蓝），场景按 `(seed / 7 + seed / 17) % 6`、色板按 `(seed / 13) % palettes.size` 由片名 hash 分配，实例样例 7 部片覆盖 6 类场景；新增 `drawGlow` / `scatterStars` 辅助与确定性 LCG 序列驱动星点/窗灯，曲线改用 `quadraticTo` 消除弃用告警。仍默认 `showBrand=false, showTitle=false`，有真实海报时真机仍优先 `AsyncImage`。
- 卡片与详情细节：`CinemaFilmCard` 与 `CinemaVideoCard` 的元信息由重复的「年份 · 公版 / CC」改为「年份 · 来源」（来源为空回退「公版 / CC」），横屏 rail 卡允许省略号截断；`CinemaFilmDetailContent` 标签行加图标（正片 `PlayArrow` / 公版片源 `CheckCircle` / CC 授权 `Info` / 在线播放 `LiveTv`）。
- 详情相关推荐：`CinemaFilmDetailContent` 新增参数 `relatedFilms`、`relatedFavoriteIds`、`resolvingRelatedId` 与 `onRelatedClick/onRelatedPlay/onRelatedFavorite` 回调；在剧情简介与许可与来源卡之间加入「更多公版推荐 / 同年代优先 · N 部」横滑架，复用 `CinemaFilmRail` 224dp 横屏视频卡。`OnlineCinemaScreen.kt` 在详情弹层内用 `remember(films, film.id)` 过滤当前片、按年份差绝对值升序取前 6 部，并用 `key(film.id)` 切换影片时重置详情滚动位置；点击相关片切到新详情、播放直接 `playFilm`、收藏走 `toggleFavoriteFilm`。
- 保留逻辑：v45/v46 的七频道、`selectChannel`、`filmRequestId` 竞态保护、2 列 16:9 网格、6 格骨架、直播控制台/片单导入/EPG/巡检/收藏与 `ModalBottomSheet` 播放逻辑全部未改。
- 预览与裁剪：`CinemaShowcaseScreenshotTest.kt` 仍 6 张；详情预览接入 `sampleFilms.drop(1).take(6)` 与收藏样例，高度先设 860dp 时底部「返回片库」被裁，调至 940dp 后完整显示；最终高度：片库 1095dp、直播 990dp、收藏 572dp、详情 940dp、暗色片库 769dp、片库加载 852dp；参考目录仅保留最终 6 个 hash 文件。
- 公告与版本：`core/AppVersion.kt` 顶部新增 `v2_6_cinema_ui_polish_2026_12_19`（「v2.6 更新：清风影厅场景与推荐增强」）排在 v46 公告之前，说明六类场景、卡片元信息/标签图标与「更多公版推荐」，保留「播放逻辑保持不变」；版本号冻结 2.6 / 26，历史公告与 `ANNOUNCEMENT_ID` 不变。
- 验证：首轮 `updateDebugScreenshotTest --tests '*CinemaShowcaseScreenshotTest*'` 4m31s 成功（含主源码与截图源码离线编译，`/home/user/qf_cinema_v47_shot.log`），二次修正详情高度 1m46s 成功（`/home/user/qf_cinema_v47_shot2.log`）；新增 `tools/test_round_v47_cinema_ui_polish.py` 全部通过（`/home/user/test_round_v47_cinema_ui_polish.out`）；`./gradlew --stop` 已停止 daemon。图册替换 `90-清风影厅-片库.png`（424578 bytes，26872615077d）、`91-清风影厅-直播.png`（431008 bytes，4c7798cb9390）、`92-清风影厅-收藏.png`（195834 bytes，aa814e27b8bf）、`93-清风影厅-影片详情.png`（258507 bytes，a8dfb75f34c5）、`94-清风影厅-暗色片库.png`（312616 bytes，1d13359fd91f）、`95-清风影厅-片库加载.png`（155370 bytes，b083521c71df），`索引.txt` 保持 98 行。旧 `test_round_v46_cinema_video_feel.py` 断言旧四套色板与旧构图关键字，已被本轮场景 2.0 取代，作为历史记录保留不再复跑。未重打 APK，未真机/模拟器运行；相关推荐切换滚动重置、真实海报加载与播放跳转仅通过编译与静态检查，未做真机点按。

## 四十三、清风影厅动效与组件增强（Round v48）

- 背景与定位：用户允许“多引入新组件和依赖增加视觉效果”。本轮在不引入额外第三方 Maven 包（离线构建稳定）的前提下，启用项目已声明但影视模块此前未用的 `com.valentinilk.shimmer:compose-shimmer:1.5.0`，并引入 Compose Foundation `HorizontalPager` 组件与 Compose 动画核心 API，把 Hero 从静态单卡升级为可滑动轮播，并补充三类动效与标题装饰。
- Hero 轮播（`CinemaHallUi.kt`）：新增 `CinemaFeaturedCarousel(films, favoriteIds, resolvingId, onPlay, onFavorite, onDetails, autoAdvance = true)`，最多取 5 部影片，使用 `rememberPagerState` + 设备端 `HorizontalPager`（16:9、8dp pageSpacing）；底部增加胶囊页码圆点（选中 18dp / 未选 6dp，`animateDpAsState`）+ `1/5` 页码；`LaunchedEffect` 每 5.2 秒自动翻页（用户滑动中不抢翻页）；`LocalInspectionMode` 布局检查分支保持静态首卡，保证截图确定性；自动翻页受 `LocalMotionEnabled` 动效开关约束。`OnlineCinemaScreen.kt` 首页编辑推荐改为 `films.take(5)` 轮播接线，播放/收藏/详情回调按当前页影片执行并保留原有逻辑。
- Ken Burns 镜头（`cinemaHeroBackdropScale`）：编辑推荐背景增加 1.02→1.10、9000ms 往返的缓慢推近缩放（`rememberInfiniteTransition + animateFloat + RepeatMode.Reverse`），通过 `graphicsLayer` 缩放，不影响布局；预览或关闭动效时静止为 1f。
- 直播呼吸灯（`CinemaOnAirPulse`）：直播中心标题左侧静态白点替换为双层呼吸灯（0.62→1.0、900ms Reverse，缩放 + 透明度），预览/关闭动效时静止。
- 骨架屏 Shimmer 与标题强调条：`CinemaSkeletonGrid` 与 `CinemaHeroSkeleton` 接入 `rememberShimmer(ShimmerBounds.Window)`；网格卡片的封面、标题、年份占位改用 `QfShimmerPlaceholder`（共享 shimmer 同步扫光），Hero 骨架外框用 `Modifier.shimmer` 并遵守 `LocalMotionEnabled`；`CinemaSectionHeader` 左侧新增 3dp×18dp 主题色渐变强调条，片库/收藏/详情相关推荐区统一生效。
- 预览与裁剪：`CinemaShowcaseScreenshotTest.kt` 仍 6 张；片库与暗色片库预览改用 `CinemaFeaturedCarousel(films = sampleFilms.take(5))`；首轮设片库 1120 / 暗色 795，实测底部留白 24.0dp / 11.8dp，二次调整为片库 1112dp / 暗色 799dp 后留白 16.0dp / 15.6dp；其余：直播 990dp、收藏 572dp、详情 940dp、加载 852dp；参考目录仅保留最终 6 个 hash 文件。
- 公告与版本：`core/AppVersion.kt` 顶部新增 `v2_6_cinema_motion_2026_12_19`（「v2.6 更新：清风影厅动效与组件增强」）排在 v47 公告之前，说明 Hero 轮播、Ken Burns、呼吸灯、Shimmer 扫光、分区强调条与动效开关，注明使用 Compose Foundation HorizontalPager 与项目已声明的 compose-shimmer，未引入额外第三方包；版本号冻结 2.6 / 26，历史公告与 `ANNOUNCEMENT_ID` 不变。
- 验证：首轮 `updateDebugScreenshotTest --tests '*CinemaShowcaseScreenshotTest*'` 4m41s 成功（含主源码与截图源码离线编译，`/home/user/qf_cinema_v48_shot.log`），二次微调高度 1m46s 成功（`/home/user/qf_cinema_v48_shot2.log`）；新增 `tools/test_round_v48_cinema_motion.py` 全部通过（`/home/user/test_round_v48_cinema_motion.out`）；`./gradlew --stop` 已停止 daemon。图册替换 `90-清风影厅-片库.png`（428936 bytes，6f6df3f70a23）、`91-清风影厅-直播.png`（431413 bytes，f3ddaacca3cf）、`92-清风影厅-收藏.png`（196683 bytes，f967487270fc）、`93-清风影厅-影片详情.png`（258507 bytes，a8dfb75f34c5）、`94-清风影厅-暗色片库.png`（315949 bytes，a7f00441955a）、`95-清风影厅-片库加载.png`（159587 bytes，9df7a6fb36e6），`索引.txt` 保持 98 行。旧 `test_round_v47_cinema_ui_polish.py` 断言片库 1095/暗色 769 与直接单卡 `CinemaFeaturedCard`，已被 Hero 轮播版式取代，保留为历史记录不再复跑。未重打 APK，未真机/模拟器运行；Pager 手势滑动、5.2s 自动翻页动画、Ken Burns、呼吸灯与 Shimmer 扫光只在预览静态帧与静态检查验证，未做真机录屏确认动效流畅度。

## 四十四、清风影厅 Lottie 加载与播放器视觉（Round v49）

- 背景与定位：v48 后用户回复“继续做”。上一轮交付建议为播放器界面动效或评估 Lottie；本轮两条线同时推进：① 首次为影视模块引入新的第三方动画依赖 `com.airbnb.android:lottie-compose:6.6.0`（Apache-2.0，经 Maven Central 拉取并确认离线缓存可用），配一份原创自绘 Lottie JSON（`app/src/main/res/raw/cinema_play_pulse.json`，60fps/120 帧循环，`pulse-ring` 外扩光环 46→96 缩放 + 85→0 透明度、`core-disc` 深夜蓝圆盘、`play` 白色播放键 92→108 呼吸缩放）；② 直播频道卡加入动态均衡器、详情播放键加入能量光环，并统一提升播放器顶/底栏视觉。
- 加载标识（`CinemaHallUi.kt`）：新增 `CinemaPlayLoader`，设备端且开启动效时通过 `rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.cinema_play_pulse))` 播放 `LottieAnimation(iterations = IterateForever)`，解析失败回退静态图；`LocalInspectionMode` 或关闭动效时走同构静态 Canvas（双层蓝环 + 深夜蓝圆盘 + 白色播放三角），避免 layoutlib 异步加载 Lottie 导致截图空白。接入点：`CinemaHeroSkeleton` 中心（66dp，替换旧 46dp 圆形静态箭头）、`CinemaVideoCard` 取源遮罩（58dp）、`CinemaFilmDetailContent` 取片源状态（40dp）。
- 直播均衡器（`CinemaEqualizerBars` / `CinemaEqualizerBar`）：4 根 3dp×14dp 圆角竖柱、2dp 间距，`rememberInfiniteTransition + animateFloat` 以 460+index×90ms 的错峰周期在 Reverse 模式下缩放（`graphicsLayer` 底部为原点），预览/关闭动效时使用 0.55/0.96/0.72/0.42 固定柱高；接入 `CinemaChannelCard` 当前节目行，位于播出时间与节目名之间，已在直播截图中可见。
- 详情播放键能量光环（`CinemaPlayHalo`）：详情 16:9 舞台中央播放键外层改为 86dp 居中容器，底层 Canvas 画双层白色静态光环（预览/关动效）或 1900ms 循环外扩淡出单环（设备端）；54dp 播放圆钮保持原位，舞台高度不变。
- 播放器视觉（`OnlineCinemaPlayerScreen.kt`）：`CinemaOnAirPulse` 由 private 改为 internal，播放器直播副标题接入呼吸红点；顶栏与多线路底栏加入常驻压暗渐变（顶部 108dp / 底部 86dp，后者仅多线路时显示）；6 个黑底胶囊统一为 42% 黑底 + 1dp 白色 14% 描边；点播副标题补齐为「点播 · 公版片源/线路 · 倍速」；缓冲状态从裸转圈改为深蓝圆角面板（32dp 主题蓝转圈 +「正在缓冲…」/「正在连接直播源…」）；快进快退提示胶囊加描边与深色底。ExoPlayer、手势、定时、倍速、投屏、画中画、全屏、续播与错误重试逻辑均未改。
- 预览与裁剪：`CinemaShowcaseScreenshotTest.kt` 仍 6 张、高度与样例不变（片库 1112dp、直播 990dp、收藏 572dp、详情 940dp、暗色 799dp、加载 852dp）；渲染后仅直播、详情、加载三张像素更新（收藏/片库/暗色未变）；实测底部留白：片库 15.8dp、暗色 15.4dp、直播 15.4dp、收藏 18.0dp、加载 16.5dp，详情底部留白约 35.6dp（外层有界容器外边距，与 v48 一致）。
- 公告与版本：`core/AppVersion.kt` 顶部新增 `v2_6_cinema_lottie_2026_12_19`（「v2.6 更新：清风影厅 Lottie 加载与播放器视觉」），排在 v48 动效公告之前；版本号仍冻结 2.6 / 26，`ANNOUNCEMENT_ID` 与历史公告不变。
- 验证：`compileDebugKotlin compileDebugScreenshotTestKotlin` 在线首次编译成功（`/home/user/qf_cinema_v49_compile.log`，5m21s，含 Lottie 依赖下载）；`updateDebugScreenshotTest --tests '*CinemaShowcaseScreenshotTest*'` 两轮均成功（`/home/user/qf_cinema_v49_shot.log` 2m5s；加大均衡器至 3dp×14dp 后 `/home/user/qf_cinema_v49_shot2.log` 2m35s，含 `compileDebugKotlin` 与截图更新）；新增 `tools/test_round_v49_cinema_lottie.py` 通过（`/home/user/test_round_v49_cinema_lottie.out`）；`./gradlew --stop` 已停止 daemon。图册替换 `90-清风影厅-片库.png`（428936 bytes，6f6df3f70a23）、`91-清风影厅-直播.png`（432036 bytes，67ca65f10ac7）、`92-清风影厅-收藏.png`（196683 bytes，f967487270fc）、`93-清风影厅-影片详情.png`（267761 bytes，31d8bec93f1a）、`94-清风影厅-暗色片库.png`（315949 bytes，a7f00441955a）、`95-清风影厅-片库加载.png`（170448 bytes，6566d3e201fb），`索引.txt` 保持 98 行。未重打 APK，未真机/模拟器运行；Lottie 实际播放流畅度、均衡器逐帧动画、详情光环外扩与播放器新遮罩/缓冲面板仅经编译、静态图与静态检查验证，未做真机录屏或点按。

## 四十五、清风影厅接入 Voyage 视频接口（Round v50）

- 背景与定位：用户要求“继续做完，还有视频接口有没有添加进去，在voyages里的”。调查确认 Voyage 1.0.17 的 16 条 HTTPS CMS 接口此前只作为视频中心“批量导入视频接口”的模板存在，清风影厅片库只请求 Internet Archive 公版库，并未真正接入这些接口。本轮把它们接入清风影厅新增的「接口」频道，公版库与直播逻辑不动；Voyage 1.1.4 APK 中未检索到同一批明文接口，因此本次范围严格限定在此前已确认的 16 条 HTTPS 预设。
- 预设与映射（`media/VoyageVideoApiPresets.kt`）：`Preset` 改为公开的 `VoyageVideoApiPreset(key, name, endpoint)`，16 条名称/地址原样保留；新增 `presets()` 与 `internal fun sources()`，生成 `id="voyage:<key>"`、`name="Voyage·<name>"`、`kind="CMS"` 的只读 `VideoApiSource`；`asImportText()` 与 `count()` 兼容原批量导入入口，未改 `VideoApiImport.kt`。
- 模型与收藏（`OnlineCinemaModels.kt`）：`CinemaFilm` 新增 `sourceKind: String = "archive"`、`playUrls: List<String> = emptyList()` 与 `isCmsSource`（`sourceKind=="cms"`）；`CinemaFavoriteStore` 读写 `sourceKind` 与最多 6 条 http/https `playUrls`，旧收藏缺字段时回退 archive / 空列表，原有 identifier/title 校验与 200 条上限不变。
- 接口频道与选择条（`CinemaHallUi.kt`）：`CinemaChannel` 在纪录片与直播之间新增 `API("接口", LIBRARY, null)`；刊头频道增至 8 个，间距由 10dp/水平 6dp 压缩为 7dp/水平 3dp 以在 390dp 内排下，徽标由「公版 · CC」改为「公版 · 接口」，副标题加入接口数。新增 `CinemaApiSourceOption` 与 `CinemaApiSourceRail`：蓝色渐变信号图标卡头 +「Voyage 视频接口 16 个」+「全部接口」及 16 个名称横滑胶囊 + 第三方不托管提示；接口卡片角标显示「接口」，元信息用「在线接口」；详情顶栏「提供方 · CMS」、舞台「正片 · 接口片源」、标签「正片 / CMS 接口 / N 条线路 / 在线播放」、推荐标题「更多同类推荐」、来源卡改「来源说明」并隐藏许可链接，说明片源由第三方 CMS 提供。
- 加载、切换与播放（`OnlineCinemaScreen.kt`）：新增 `loadApiFilms(reset)`，按 `apiSourceKey` 选全部/单接口，经 `searchVideoSources(sources, keyword, page)` + `mergeVideoSearchEntries()` 聚合（每源 12s 超时、并发 4），部分接口失败不影响其余出片，全部失败才展示错误；空关键词走接口默认列表分页，关键词进入 `wd`。`VideoEntry.toCinemaFilm()` 映射为 `cms:` 开头的稳定 identifier、`sourceKind="cms"`、`provider=sourceLabel`，直链取各线路首集 URL 去重最多 5 条。`selectChannel` 切到接口时清空并加载，切回公版分类或从接口切回时由 `filmsAreApi` 强制重载公版库；首次进入按已保存频道分支；顶部刷新、搜索、错误重试、加载更多、空态与底部说明均区分接口/公版。`playFilm` 对 CMS 直接以单 URL 或 JSONArray 多线路调用 `openPlayer`，不调用 `resolveFilm`；无直链时给出状态提示。收藏在收藏页复用同一 `CinemaFilmCard` 与详情弹层。
- 预览与图册：`CinemaShowcaseScreenshotTest.kt` 由 6 张扩为 8 张，新增 `CinemaApiShowcaseScreenshot`（1068dp，含选择条、接口 Hero、2×2 接口卡片与底部声明）与 `CinemaApiDetailShowcaseScreenshot`（894dp，含 CMS 徽标/标签/来源说明/同类推荐）；`sampleApiFilms` 4 部为 `sourceKind="cms"` 样例。实测底部留白：接口 17.1dp、接口详情 15.6dp、片库 16.4dp、暗色 16.0dp、直播 16.0dp、收藏 18.7dp、加载 16.8dp；参考目录仅保留最终 8 个 hash 文件。图册同步替换 `90`–`95` 并新增 `96-清风影厅-接口.png`（386476 bytes，ab62ce0d7dfd）、`97-清风影厅-接口详情.png`（265218 bytes，49fbb315dd9a），`索引.txt` 100 行；90=`6e969200baca`、91=`b013142106fe`、92=`5f713644ff0a`、93=`31d8bec93f1a`（未变）、94=`dbe3f4ba3e8c`、95=`e23e5c08a733`。
- 公告与版本：`core/AppVersion.kt` 顶部新增 `v2_6_cinema_voyage_api_2026_12_19`（「v2.6 更新：清风影厅接入 Voyage 视频接口」）排在 v49 前，写明 16 条来源名称、单接口/聚合、直链多线路回退、第三方不托管与未改版本号；版本仍为 2.6 / 26，`ANNOUNCEMENT_ID` 与历史公告不变。
- 验证：`compileDebugKotlin` 离线成功（`/home/user/qf_cinema_v50_compile.log`，2m8s；首次因公开函数暴露 internal `VideoApiSource` 失败，已把 `sources()` 改 internal）；`updateDebugScreenshotTest --tests '*CinemaShowcaseScreenshotTest*'` 四轮成功（`/home/user/qf_cinema_v50_shot.log` 2m18s、`/home/user/qf_cinema_v50_shot2.log` 2m38s、调高度后 `/home/user/qf_cinema_v50_shot3.log` 1m48s、最终徽标宽度限制与公告/日志收尾后 `/home/user/qf_cinema_v50_final_shot.log` 1m55s）；最终 `compileDebugKotlin compileDebugScreenshotTestKotlin` 离线成功（`/home/user/qf_cinema_v50_compile_final.log`，1m49s）。新增 `tools/test_round_v50_cinema_voyage_api.py` 33/33 通过（`/home/user/test_round_v50_cinema_voyage_api.out`）。外网抽样（VM `curl`，非真机）：`https://cj.rytvapi.com/api.php/provide/vod?ac=videolist&pg=1` 返回 `code:1`、`pagecount:4630`、`total:92594`；关键词 `wd=流浪地球` 返回 `total:5`；`https://api.ffzyapi.com/api.php/provide/vod/` 与 `https://cj.lziapi.com/api.php/provide/vod/` 当次返回 HTTP 503（上游连接超时），其余 13 个接口未逐一实测。未重打 APK，未真机/模拟器运行；接口页真实点按、播放器直链播放、多线路回退与收藏跨启动恢复仅通过编译、静态图、外网抽样与静态检查验证，未做端到端真机播放。

## 四十六、清风影厅剧集选集与线路切换（Round v51）

- 背景与定位：v50 交付后给出 A/B/C 三个方向，推荐并已完成 A（16 条 Voyage HTTPS 预设接入），C 为“剧集选集与线路面板”；用户回复“继续”，本轮按 C 推进 v51。v50 的接口影片只把各线路首集压平成 `playUrls`，详情没有剧集列表、不能选线路与集数；本轮保留完整线路/剧集树，新增详情「选集与线路」面板，并按所选剧集播放与同集换线。
- 数据模型（`OnlineCinemaModels.kt`）：新增 `CinemaCmsEpisode(index, title, url)` 与 `CinemaCmsLine(name, episodes)`；`CinemaFilm` 新增 `cmsLines: List<CinemaCmsLine> = emptyList()`；新增只读属性 `cmsDisplayLines`（优先清洗后的剧集树，旧收藏或只有直链时把 `playUrls` 每条映射为单集“正片”线路，兼容 v50 收藏）、`cmsLineCount` 与 `cmsEpisodeCount`。`CinemaFavoriteStore` 读写 `cmsLines`（最多 6 条线路 × 500 集、URL 仅 http/https、标题 80 字、线路名 24 字），旧数据缺字段回退空列表，原 `playUrls` 仍保留。
- 映射与播放（`OnlineCinemaScreen.kt`）：`VideoEntry.toCinemaFilm()` 保留 `cmsLines` 线路名与每集标题/URL，按 URL 去重，`playUrls` 继续取各线路首集作为兼容回退。`playFilm(film, episode: CinemaCmsEpisode? = null)`：CMS 主线路优先取所选集 URL，否则取当前线路首集；其他线路按 `episode.index` 匹配同一集作为回退（匹配不到再按位置回退），与 `playUrls` 一起经 http/https 校验、去重、封顶 5 条后转给 `openPlayer`，使播放器原有线路条可切换同集线路；播放页标题在非“正片”时显示「片名 · 集名」。详情弹层 `onPlay` 回调改为 `(CinemaCmsEpisode?) -> Unit` 并传入所选集；公版影片保持原逻辑。
- 详情选集面板（`CinemaHallUi.kt`）：新增 `cmsEpisodeLabel` 与 `CinemaCmsPicker`，用 `rememberSaveable(film.id)` 保存线路、集数与展开状态。仅线路 >1 或集数 >1 时显示，位于播放/收藏按钮行与「剧情简介」之间：标题「选集与线路」+ 右侧「N 条线路 · M 集 / 正片」；线路横滑胶囊带选中对勾与线路名（选中主题蓝底白字，未选浅灰描边）；剧集按 5 列网格排布，集名 ≤6 字（如“第1集/正片”）直接显示，否则回退“第N集”，选中集为浅蓝底+蓝描边+粗体；超过 15 集默认先显示前 15 集与「展开全部 N 集」胶囊，切线路重置集数与折叠。舞台播放键、主按钮均播放当前所选集，剧集时按钮文案改「播放 第N集」；舞台底部标签与标签行按剧集/正片切换，线路数/集数改读 `cmsLineCount`/`cmsEpisodeCount`，CMS 标签精简为「剧集|正片 / CMS 接口 / N 条线路 / M 集」四项，390dp 内完整显示（去掉会溢出的「在线播放」），保留公版四标签。
- 预览与图册：`CinemaShowcaseScreenshotTest.kt` 仍 8 张；`sampleApiFilms[0]` 补 3 条线路 ×「正片」样例；新增 `sampleApiSeries`（《三体》2023，如意线路 / 量子线路各 18 集），接口详情预览改用该剧集，高度由 894dp 调至 **1232dp**（实测首设 894dp 时内容被截断；用 1400dp 测量完整内容底端为 1191.7dp，按外层容器底部留白 39.6dp 定稿，最终留白 40.0dp）；旧公版详情仍 940dp 且视觉不变。图册 `97-清风影厅-接口详情.png` 更新为选集面板版（353514 bytes，5d7225477cca），`91-清风影厅-直播.png` 因 EPG 时间重渲染更新（432369 bytes，5aab6e06a988），`90/92/93/94/95/96` 未变；`索引.txt` 仍 100 行。参考目录清理旧详情 hash，仅保留 8 个最新文件。
- 公告与版本：`core/AppVersion.kt` 顶部新增 `v2_6_cinema_episode_picker_2026_12_20`（「v2.6 更新：清风影厅剧集选集与线路切换」）排在 v50 前，说明选集与线路面板、展开全部、按集播放、同集换线、收藏持久化及版本仍为 2.6 / 26；`ANNOUNCEMENT_ID` 与历史公告未改。
- 验证：首轮 `compileDebugKotlin compileDebugScreenshotTestKotlin` 因插入函数时 `@Composable` 注解错位到 `cmsEpisodeLabel` 失败（`/home/user/qf_cinema_v51_compile.log`），修正后成功；`updateDebugScreenshotTest --tests '*CinemaShowcaseScreenshotTest*'` 成功多轮（`/home/user/qf_cinema_v51_shot.log` 2m5s、测高 `/home/user/qf_cinema_v51_shot_measure.log` 1m43s、18 集版 `/home/user/qf_cinema_v51_shot2.log` 1m49s、定高 `/home/user/qf_cinema_v51_shot3.log` 2m36s、精简标签后 `/home/user/qf_cinema_v51_final_shot.log` 2m35s）；最终离线编译见 `/home/user/qf_cinema_v51_compile_final.log`；新增 `tools/test_round_v51_cinema_episode_picker.py` 35/35 通过（`/home/user/test_round_v51_cinema_episode_picker.out`）。旧 `test_round_v50_cinema_voyage_api.py` 中断言详情使用 `film.playUrls.size` 生成线路数与包含“在线播放”CMS 标签的项已被 v51 取代，保留作历史不再复跑。未重打 APK，未真机/模拟器运行；选集点按、播放器同集换线、收藏跨启动恢复与展开按钮真实交互仅通过编译、截图与静态检查验证，未做真机端到端播放。

## 四十七、清风影厅播放器内选集抽屉与线路名（Round v52）

- 背景：v51 收尾时推荐继续做「播放器内选集抽屉」，用户回复“继续”，本轮按此方向落地 v52；不改 v45–v51 既定的横屏视频风流媒体视觉，只补播放器内的剧集切换与真实线路名。
- 播放会话与数据源（新增 `CinemaPlaybackSession.kt`）：新增 `CinemaPlayerSource(urls, lineLabels, activeLineIndex, episodeIndex)`、`CinemaPlaybackSession(filmId, filmTitle, lines, activeLineIndex, episodeIndex)` 与内存仓库 `CinemaPlaybackSessionStore`（最多保留 12 个会话）。`buildCinemaPlaybackSession` 清洗线路（仅 http/https、6 条线路 × 500 集、线路名 24 字）并按原始线路身份定位当前集；`buildCinemaPlayerSource` 统一生成播放列表——所选线路当前集为主 URL，其余线路优先按集号、否则按位置取同一集，去重封顶 5 条，并输出真实线路名（空名回退「线路 N」）；`cinemaEpisodeShortLabel` 与 `cinemaPlayerTitleFor` 复刻详情页集数标签与「片名 · 第N集」标题规则（正片不加后缀）。
- 详情到播放器（`OnlineCinemaScreen.kt`、`MainScreen.kt`）：`openPlayer` 增加可选 `seriesKey`，非空时以 `&series=...` 附在路由后；`MainScreen` 的 `ONLINE_CINEMA_PLAY` 路由声明 `series={series}` 默认空并传给播放器；播放器签名增加 `encodedSeries: String = ""`，旧调用兼容。`playFilm` 的 CMS 分支不再只传压平直链，而是构建完整会话、`CinemaPlaybackSessionStore.put` 取得短 token 传给播放器，标题改由会话当前集生成；完整 6×500 剧集树不进入导航路由。
- 播放器状态与交互（`OnlineCinemaPlayerScreen.kt`）：载入会话后维护 `activeSession` 与 `sourceSet`，用 `rememberSaveable` 保存线路/集数/展开状态（旋转恢复）。底栏左侧新增蓝色描边胶囊「选集 · 第N集」，点开底部抽屉；底部线路条使用真实线路名（如「如意线路」「量子线路」），点播激活态改为播放器蓝 `#6EA8FF`，直播仍用珊瑚红 `#FF8A80`。副标题「点播 · 线路名 · 分片数 · 倍速」与自动换线报错提示（“如意线路 不可用，正在切换下一条…”）均改读当前线路名。`applyEpisodeSelection` 切集：重置 `sourceIndex=0`、清 `pendingSeekMs=-1`（新集按该集历史进度或从头播）、更新标题/重载；抽屉内切线路：优先目标线路同集号、否则同位置，并带上当前播放位置保持续看。返回键优先关闭抽屉；`DisposableEffect(exoPlayer, sourceSet)` 随选集刷新监听，避免闭包持有旧线路列表。
- 选集抽屉 UI（`CinemaPlayerEpisodeDrawer`，internal 可复用）：深色玻璃底（`#101827` + 白色 10% 描边、顶部 24dp 圆角、阴影 18dp），顶部拖拽条、标题「选集 · 片名」、副标题「线路 · N 集 · M 条线路」与关闭圆钮；多线路时横滑线路胶囊，选中为蓝底深字加播放三角；剧集为 `LazyVerticalGrid` 5 列（每格 48dp、圆角 11dp，最大高度 276dp 可滚动），当前集为蓝底 +「播放中」，其余深灰半透；底部左「正在播放 · 第N集」、右「点按集数立即切换」。点空白遮罩或关闭按钮收起。
- 预览与图册：`CinemaShowcaseScreenshotTest.kt` 由 8 张扩为 9 张，新增「清风影厅播放器选集」390×620dp，复用 `CinemaPlayerEpisodeDrawer` 叠在 16:9 深夜蓝模拟视频画面（遮罩压暗）上，展示《三体》如意线路 18 集、第 3 集播放中；首轮 700dp 底部出现黑色空隙，定稿 620dp 让 16:9 画面与抽屉无缝相接。图册新增 `98-清风影厅-播放器选集.png`（82387 bytes，4048b54bbb8c），`91-清风影厅-直播.png` 因 EPG 时间重渲染更新（432633 bytes，d12d1a38d406），`90/92/93/94/95/96/97` 未变；`索引.txt` 扩为 101 行；参考目录删除旧 700dp 参数 hash（`768c7584`），只保留 9 张。
- 公告与版本：`core/AppVersion.kt` 新增 `v2_6_cinema_player_episodes_2026_12_20`（「v2.6 更新：清风影厅播放器内选集与线路名」）置顶在 v51 前，说明选集抽屉、真实线路名、同集换线、内存会话与进程回收后回退；版本仍为 2.6 / versionCode 26，`ANNOUNCEMENT_ID` 未改。
- 验证：首轮离线编译成功（`/home/user/qf_cinema_v52_compile.log`，3m43s）；补预览 `height` 导入后最终编译成功（`/home/user/qf_cinema_v52_compile_final.log`，1m6s）；预览渲染先 700dp 版（`/home/user/qf_cinema_v52_shot.log`，2m6s），定稿 620dp 最终渲染成功（`/home/user/qf_cinema_v52_final_shot.log`，2m6s）；新增 `tools/test_round_v52_cinema_player_episodes.py` 33/33 通过（`/home/user/test_round_v52_cinema_player_episodes.out`）；旧 `test_round_v51_cinema_episode_picker.py` 的“预览 8 张/参考目录 8 张”断言已被 v52 的 9 张取代，保留历史不再复跑。未重打 APK，未真机/模拟器点按：抽屉开合、切集重载、同集换线与进度保留、旋转恢复仅经过编译、预览截图与静态检查验证，未做真机端到端播放。
- 已知边界：会话只在内存，进程被系统回收后播放器退回路由直链与普通线路胶囊（不显示选集入口，也不崩溃）；选集抽屉只负责选线路/集数，没有自动下一集倒计时；切集时若该集有历史进度会按原逻辑续播。

## 四十八、清风影厅片尾自动下一集与完结提示（Round v53）

- 背景：v52 收尾时推荐继续做「自动连播下一集 + 片尾下一步提示」，用户回复“继续”，本轮按此方向落地 v53，把播放器选集链路补成追剧闭环；不改已有详情页、选集抽屉、公版与直播布局。
- 片尾检测与状态（`OnlineCinemaPlayerScreen.kt`）：新增 `AUTO_NEXT_SECONDS = 5` 与 `endCardVisible` / `endCountdown` 状态；`Player.Listener.onPlaybackStateChanged` 在 `STATE_ENDED` 时调用 `beginEndCard()`。`hasNextEpisode()` 按当前线路 `episodeIndex < lastIndex` 判断；`beginEndCard()` 对直播与无会话直接返回，有下一集时置 5 秒倒计时，最后一集时置 0 并进入完结态。倒计时由 `LaunchedEffect(endCardVisible, endCountdown, activeSession?.activeLineIndex, activeSession?.episodeIndex)` 每秒 `delay(1_000)` 递减，归零调用 `playNextEpisode()`；`playNextEpisode()` 复用 `applyEpisodeSelection(activeLineIndex, episodeIndex + 1, keepPosition = false)`，`applyEpisodeSelection` 成功切换后同步清空片尾状态。`replayCurrentEpisode()` 执行 `seekTo(0L) + play()` 并收起片尾卡；`cancelAutoNext()` 收起卡片并提示“已取消自动连播”。
- 取消与防误跳：返回键在抽屉之后优先关闭片尾卡并清倒计时；打开选集入口、在抽屉里切线路/切集、重播都会先取消倒计时，不会在后台误跳集；片尾卡背景根容器加空 `clickable` 拦截点击，避免透传到底层播放控件或底栏。
- 片尾卡 UI（`CinemaPlayerEndCard`，internal 可复用）：全屏 46% 压暗遮罩 + 居中玻璃卡（最大宽 344dp、圆角 24dp、`#F20E1728`、播放器蓝 30% 描边、阴影 20dp）。有下一集时：左上「片尾 · 即将自动播放」胶囊、右上 46dp 倒计时环（`CircularProgressIndicator` 进度随秒数变化 + 「5秒」）、主标题「下一集 · 第N集」、副标题「片名 · 线路 · 已播完 当前集」、蓝色提示「N 秒后自动播放下一集」、主按钮「立即播放下一集」、次按钮「重播本集 / 取消连播」。最后一集时：胶囊与主标题切换为「片尾 · 全剧完结 / 已播完最后一集」，右上「END」徽标，副标题「片名 · 线路 · 共 N 集」，说明文案 + 主按钮「重播本集」+ 次按钮「打开选集（可点时）/ 返回」；单集或线路仅一集时也走完结态且不显示打开选集。
- 预览与图册：`CinemaShowcaseScreenshotTest.kt` 由 9 张扩为 11 张，抽出 `CinemaPlayerStageBackdrop()` 复用在选集/片尾预览；新增「清风影厅片尾提示」（390×620dp，《三体》如意线路第 3 集播完，下一集第 4 集、倒计时 5 秒）与「清风影厅全剧完结」（第 18 集播完，共 18 集）。图册新增 `99-清风影厅-片尾提示.png`（77993 bytes，77c7b425ea34）与 `100-清风影厅-全剧完结.png`（72195 bytes，01bc20abdbdc）；`98` 未变，`91-清风影厅-直播.png` 随 EPG 时间重渲染更新（432528 bytes，4094af3579f4），`90/92/93/94/95/96/97` 未变；`索引.txt` 扩为 103 行，参考目录保持 11 张。
- 公告与版本：`core/AppVersion.kt` 新增 `v2_6_cinema_auto_next_2026_12_20`（「v2.6 更新：清风影厅片尾自动下一集」）置顶在 v52 前，说明 5 秒倒计时圆环、立即播放/重播/取消连播、完结态与取消机制；版本仍为 2.6 / versionCode 26，`ANNOUNCEMENT_ID` 与历史公告未改。
- 验证：首轮离线编译成功（`/home/user/qf_cinema_v53_compile.log`，3m33s）；补片尾卡背景拦截点击后最终编译成功（`/home/user/qf_cinema_v53_compile_final.log`，1m47s）；预览渲染首轮成功（`/home/user/qf_cinema_v53_shot.log`，2m9s），补点击拦截后最终渲染成功（`/home/user/qf_cinema_v53_final_shot.log`，1m58s）；新增 `tools/test_round_v53_cinema_auto_next.py` 27/27 通过（`/home/user/test_round_v53_cinema_auto_next.out`）。旧 `test_round_v52_cinema_player_episodes.py` 中“预览 9 张 / 参考目录 9 张 / 索引 101 行”的计数断言已被 v53 的 11 张 / 103 行取代，保留历史不再复跑。未重打 APK，未真机/模拟器点按；倒计时自动切集、重播、取消连播、完结态按钮仅通过编译、预览与静态检查验证，未做真机端到端播放。
- 已知边界：自动下一集只在“当前线路”内向后走一集，线路本身播完即进入完结卡，不会自动切到其他线路找更多集；5 秒倒计时目前为固定值，没有加全局开关/设置项；会话在进程回收后丢失时不会显示片尾卡，退回原生播放器结束状态。
## 四十九、清风影厅继续观看与剧集进度角标（Round v54）

- 背景：v53 收尾时推荐继续做「继续观看」与剧集进度角标，用户回复“继续”，本轮按此方向落地 v54，把“看到第几集、看到哪里”从播放器内内存态升级为本机持久化并回写到片库、收藏与详情；不改 v45–v53 已有的横屏流媒体视觉、选集抽屉与片尾自动连播逻辑。
- 进度模型与存储（新增 `media/onlinecinema/CinemaWatchStore.kt`）：`CinemaWatchProgress` 记录片名、影片标识、线路索引/线路名、集索引/集号/集名/集标签/总集数、集 URL、播放位置、时长与更新时间；派生 `progressFraction`、`isCompleted`（时长 >0 且位置 ≥95%）、`progressPercent`、`badgeLabel`（多集未看完「看到 第N集」、多集最后一集看完「已看完」；单集看完「已看完」、有进度「已看 N%」、否则「正片」）。`resolveWatchTarget` 先按集 URL 匹配，再按线路名 + 集号，再按保存索引 clamp；`continueWatchingFilms` 按更新时间倒序、按影片去重、最多 6 部；`watchForFilm` 依次按 identifier、filmIdentifier、片名+来源类型匹配。`CinemaWatchStore` 使用 SharedPreferences `qf_cinema_watch_v1` / `film_progress`，最多 120 条，写入前校验标识/片名非空与 URL 为 http/https，所有字段长度与数值有上限，读写/删除加 `@Synchronized` 避免主线程与 15 秒后台循环并发覆盖。
- 会话与播放器（`CinemaPlaybackSession.kt`、`OnlineCinemaPlayerScreen.kt`）：`CinemaPlaybackSession` 与 `buildCinemaPlaybackSession` 增加可选 `filmIdentifier` 与 `resumePositionMs`（默认兼容旧调用）；播放器 `pendingSeekMs` 初始值取会话的 `resumePositionMs`，从片库/收藏续播时首帧直接跳到上次位置。新增 `saveWatchProgress` 在五处写进度：每 15 秒点播播放循环、`applyEpisodeSelection` 切集/换线（保留进度时带旧位置，否则 0）、`beginEndCard`（记片尾完成态）、`replayCurrentEpisode`（归零）以及退出 `DisposableEffect` 释放前；直播不写追剧进度。返回片库/收藏时由 `OnlineCinemaScreen` 的 `LocalLifecycleOwner` `ON_RESUME` 刷新 `watchByFilm` 与收藏列表。
- 续播解析与入口（`OnlineCinemaScreen.kt`）：`resumeTargetFor` 依据 `resolveWatchTarget` 定位上次线路/集数，仅当集 URL 一致且未看完时带上上次位置；`playFilm(film, episode, initialPositionMs)` 把影片标识与续播位置写入会话。新增 `playFilmWithWatch`：片库 Hero/热门架/网格、收藏「继续观看」架与收藏网格点击播放时自动回到上次集数与进度；详情内手动点选具体一集时只在同集未看完时续播，否则从 0 开始。片库与收藏顶部在有进度时显示「继续观看」横滑栏（`continueWatching` / `continueWatchingFavorites`，副标题「N 部 · 从上次集数与进度续播」），操作回调复用原有详情、收藏与播放逻辑。
- 卡片与详情视觉（`CinemaHallUi.kt`）：新增 `CinemaWatchBadge`（深蓝底 `#E60B1426`、播放器蓝 55% 描边、10dp 播放三角 + 8.5sp 白字，如「看到 第3集」「已看 62%」）与 `CinemaWatchProgressLine`（2.5dp 高、`#6EA8FF` 进度、白色 22% 轨道）。`CinemaFilmCard` 底部叠加进度条 + 左下追剧徽标；`CinemaVideoCard` 左上标签列追加徽标并在底部加进度条；`CinemaFilmRail` 新增 `watchByFilm` 并透传；`CinemaFilmDetailContent` 新增 `watch` / `relatedWatchByFilm`，用 `rememberSaveable(film.id)` 以解析出的线路与集数作为初始选中值，当前集与未看完记录一致时主按钮显示「继续播放 第3集 · 35%」（时长为 0 时省略百分比），相关推荐架显示进度徽标。
- 预览与图册：`CinemaShowcaseScreenshotTest.kt` 仍 11 张；新增 `sampleWatchByFilm`（《三体》如意线路第 3 集 840000/2400000=35%，「看到 第3集」；《流浪地球》正片 3720000/6000000=62%，「已看 62%」）；片库/收藏/暗色片库/接口预览加入「继续观看」架与带进度卡片，片库高度 1112→1340dp、收藏 572→792dp、暗色 799→1020dp、接口 1068→1296dp，接口详情仍 1232dp 且按钮变「继续播放 第3集 · 35%」、第 3 集高亮、相关推荐《流浪地球》带「已看 62%」徽标与进度条。图册更新 90（546229 bytes，89f9a0b0135a）、91 直播（432659 bytes，05a23172684d）、92（325023 bytes，af0d23fa66fe）、94（432183 bytes，18db2ba381f3）、96（517923 bytes，ade51ee9ff40）、97（360786 bytes，553cf8a790be）；93/95/98/99/100 未变；`索引.txt` 保持 103 行，参考目录清理 4 个旧高度 hash 文件只保留 11 张最新图。
- 公告与版本：`core/AppVersion.kt` 新增 `v2_6_cinema_watch_progress_2026_12_20`（「v2.6 更新：清风影厅继续观看与剧集进度」）置顶在 v53 前，说明继续观看栏、卡片徽标、详情续播、15 秒/切集/退出/片尾写入、95% 完结判定与仅本机保存；版本仍为 2.6 / versionCode 26，`ANNOUNCEMENT_ID` 与历史公告未改。
- 验证：首轮离线编译成功（`/home/user/qf_cinema_v54_compile.log`，3m48s）；首轮预览渲染成功（`/home/user/qf_cinema_v54_shot.log`，2m9s）；补“时长未知不显示百分比”后最终编译与渲染见 `/home/user/qf_cinema_v54_compile_final.log` 与 `/home/user/qf_cinema_v54_final_shot.log`；新增 `tools/test_round_v54_cinema_watch_progress.py` 全部通过（`/home/user/test_round_v54_cinema_watch_progress.out`）。旧 `test_round_v53_cinema_auto_next.py` 的“11 张预览 / 103 行”计数仍成立，但其 `beginEndCard` 精确源码片段因新增进度写入已过时，保留历史不再复跑。未重打 APK，未真机/模拟器点按；真实播放器 15 秒落盘、退出续播、跨重启进度恢复、详情自动选线路/集数与卡片徽标仅通过编译、预览截图与静态检查验证，未做真机端到端播放。
- 已知边界：追剧进度只保存在本机，与收藏相互独立，不随收藏导入/导出迁移；直播与公版影片不记录剧集进度；同一部剧同时只有一条记录（以最近观看的线路/集数为准）；进度写入依赖 SharedPreferences `apply`，极端断电时最后一次写入可能丢失，但 15 秒周期会持续补写。


## 五十、清风影厅观看记录中心：跨频道续播、已看标注与直播历史（Round v55）

- 背景：用户要求“abc做完补全功能全面检查bug设计问题然后编译”，即在 v54 基础上完成 A 跨频道继续观看缓存、B 播放器选集抽屉「已看/正在追」、C 公版影片与直播观看记录卡片，并做一次全面 bug/设计检查后编译。本轮不改 v45–v54 的横屏流媒体视觉骨架，只补齐观看记录闭环。
- 存储与快照（`media/onlinecinema/CinemaWatchStore.kt` 整体重写）：`CinemaWatchProgress` 新增 `watchedEpisodeNumbers: List<Int>`，`save()` 合并旧记录、当前已看集与本次完结集（`isCompleted` 时加入 `episodeNumber`，去重排序、上限 500）；新增 `CinemaLiveHistory(channelId, name, url, backupUrls, group, logo, tvgId, watchedAt)`。进度继续使用 `film_progress`（最多 120 条），新增 `film_snapshots`（最多 40 部、每部 6 线路 × 500 集、总字符预算 700000，超预算跳过后续快照）与 `live_history`（最多 12 条）。新增 `continueWatchingAll(watchByFilm, snapshots, preferredFilms)`（当前已加载影片 → 快照 → `watchToFilmSnapshot` 旧记录回退，按更新时间倒序、去重、最多 6 部）、`watchToFilmSnapshot()`（兼容 v54 无快照记录：公版回退 `playUrls`，接口回退单线路单集）、`rememberFilm()/snapshots()`、`liveHistory()/recordLive()/removeLive()/clearLiveHistory()`、`remove()` 同步删进度与快照、`clearWatchHistory()` 仅删进度与快照两键；全部读写方法 `@Synchronized`，URL、标题、集数、时长等均有校验与上限。
- A 跨频道继续观看（`OnlineCinemaScreen.kt`、`MainScreen.kt`）：主屏维护 `watchRecords / filmSnapshots / liveHistory` 与统一 `refreshWatchState()`，`ON_RESUME` 时一并刷新；片库改为 `continueWatchingAll(watchByFilm, filmSnapshots, films)`，并把「继续观看」栏移出 `films.isNotEmpty()` 包体，公版频道未加载出片或加载失败时也能显示接口与公版记录；片库、收藏两处继续观看分区标题新增「管理」入口。CMS 播放前同步 `rememberFilm(film)` 再导航（离开页面会取消 `rememberCoroutineScope`，异步写入会被打断），公版在解析片源后于 IO 线程保存 `playback.film` 快照再进播放器。`openPlayer()` 新增可选的 `watchFilm / watchKind / initialResumeMs`，把 `film`（Base64 URL-safe 标识）、`kind`、`resume` 写入 `ONLINE_CINEMA_PLAY` 路由；`MainScreen` 增加对应 `film/kind/resume` 参数与默认值并传给播放器。`resumeTargetFor()` 对公版按 `sourceKind` 匹配未看完记录并返回上次位置，接口影片仍按集 URL/线路名/集号解析。
- A 管理弹层与清空确认（`CinemaHallUi.kt`、`OnlineCinemaScreen.kt`）：新增 `CinemaWatchManagerContent(records, onOpen, onRemove, onClear, onDismiss, modifier)`，用 Material3 `ModalBottomSheet` 承载：标题「观看记录」+ 「N 部 · 按最近观看排序 · 仅保存在本机」、关闭圆钮、可在 430dp 内滚动的记录卡（接口深蓝信号图标 / 公版青绿场记板图标 +「接口剧集/公版影片」胶囊 + 线路名与进度文案 + `LinearProgressIndicator` + 单条删除按钮）、底部「清空全部」与蓝色「完成」；空态给出引导文案。屏幕层新增 `showWatchManager / showClearWatchConfirm / showClearLiveConfirm`，点记录先取快照（缺失则 `watchToFilmSnapshot`）再 `playFilmWithWatch`，移除和清空后调用 `refreshWatchState()`；清空确认对话框明确“收藏、直播源与直播记录不受影响”。
- B 播放器「已看/正在追」（`OnlineCinemaPlayerScreen.kt`）：`CinemaPlayerEpisodeDrawer` 新增 `watchedEpisodeNumbers: Set<Int> = emptySet()` 与 `currentEpisodeProgressPercent: Int? = null`；非当前且已看完的集数格子改为深蓝底 + 蓝描边 + `Icons.Default.Check` +「已看」，当前集显示「正在追」或「正在追 · N%」并加 2dp 细进度条；格子高度 48dp→50dp。播放器新增 `activeWatchRecord`，`LaunchedEffect(episodeDrawerOpen, filmIdentifier, activeEpisode.url)` 从仓库读取当前影片记录（把集 URL 作为 key，抽屉内换线后也会刷新），传给抽屉；公版无会话播放走 `saveWatchProgress(null, ...)` 写单集记录（`archive:<identifier>`、`公版片源`、`正片`），`beginEndCard()` 公版分支按片尾位置写入完结，15 秒循环改为无条件调用 `saveWatchProgress`。
- C 直播最近观看与公版进度（`CinemaHallUi.kt`、`OnlineCinemaScreen.kt`）：新增 `CinemaLiveHistoryCard(history, nowMs, onOpen, onRemove, modifier)`（176×112dp 深蓝渐变卡：呼吸红点 +「直播」、关闭移除圆钮、频道名、分组 · 相对时间、底部「▶ 继续观看」）；直播页在片单条下方新增「最近观看」分区（副标题「N 个直播频道 · 点按继续观看」、右侧「清空」带确认对话框），`openChannel()` 打开前 `recordLive(channel)` 并刷新列表，历史点开优先复用当前片单里的频道、否则按历史 URL/备用线路重建频道。公版详情 `selectedWatch` 改为非 CMS 按 `saved.sourceKind == film.sourceKind` 判定，未看完且 position>0 时主按钮显示「继续播放 · 38%」，卡片/详情底部进度条同步显示公版进度。
- 全面检查与修复的记录：① 首轮编译失败于 `CinemaHallUi.kt` 使用 `Modifier.clickable` 但缺少 `androidx.compose.foundation.clickable` 导入，已补；② 首版直播历史卡 98dp + `Arrangement.SpaceBetween` 在预览字高下把底部「继续观看」挤出卡片外，改为 112dp + `weight` 弹性间距 + 显式 `lineHeight`，移除钮 20dp→24dp；③ 新进度条与原有 `CinemaWatchProgressLine` 在 Material3 1.5 下会在右端画出默认 stop indicator 圆点并留 gap，统一传入 `gapSize = (-1).dp` 与 `drawStopIndicator = {}`（管理面板、卡片/详情、抽屉三处），并确认关联推荐与接口页进度条也同步干净；④ CMS 快照写入改为导航前同步执行，防止 composable 离开组合后 IO 协程被取消导致快照丢失；⑤ 抽屉 `LaunchedEffect` 增加当前集 URL，修复抽屉内换线后记录不刷新的问题；⑥ 管理面板/清空确认/直播清空确认互不误关；⑦ 首页继续观看样例顺序按 `updatedAt` 真实倒序调整为《三体》《城市之光》《流浪地球》，让公版卡片在 390dp 首屏可见。
- 预览与图册：`CinemaShowcaseScreenshotTest.kt` 由 11 张扩为 12 张，新增「清风影厅观看记录」390×600dp（底部抽屉形态，含 4 条样例：《三体》看到第 3 集 35%、《流浪地球》已看 62%、《城市之光》公版 38%、《大都会》已看完）；`sampleWatchByFilm` 增加《三体》`watchedEpisodeNumbers=[1,2]` 与《城市之光》38% 公版记录；片库/收藏/暗色继续观看栏改成 3 部并带「管理」，直播预览新增双方「最近观看」卡片且高度 990→1184dp，公版详情传入 `watch` 与 `relatedWatchByFilm` 显示「继续播放 · 38%」，播放器选集预览传入已看第 1/2 集与当前 35%。最终高度：片库 1340、直播 1184、收藏 792、详情 940、暗色片库 1020、片库加载 852、接口 1296、接口详情 1232、播放器选集 620、片尾提示 620、全剧完结 620、观看记录 600dp；参考目录清理旧直播 hash（`a596d377`、`62073e3f`）等残留，只保留最终 12 张。图册更新 90–101：90（547979 bytes，d5d502bd410d）、91 直播（548324 bytes，a70063bb05ff，最终渲染后重新同步）、92（326883 bytes，ac65542a0d65）、93（270026 bytes，ec22b656df46）、94（434239 bytes，dd8e2ddecfbc）、95（171110 bytes，e23e5c08a733，未变）、96（517616 bytes，d688d3f82ab6）、97（360736 bytes，7b26b256e93e）、98（87217 bytes，a46ff14e2a08）、99（77993 bytes，77c7b425ea34，未变）、100（72195 bytes，01bc20abdbdc，未变）、101 新增「101-清风影厅-观看记录.png」（124707 bytes，42ac2934223c）；`索引.txt` 扩为 104 行。93/96/97 字节变化来自关联推荐/接口卡片进度条去掉停止点。
- 公告与版本：`core/AppVersion.kt` 新增 `v2_6_cinema_watch_center_2026_12_20`（「v2.6 更新：清风影厅观看记录中心与跨频道续播」）置顶在 v54 前，说明跨频道继续观看、管理面板、120 进度 / 40 快照 / 12 直播上限、选集已看与正在追、公版进度、最近观看与仅本机保存；版本号仍为 2.6 / versionCode 26，`ANNOUNCEMENT_ID` 与历史公告未改。
- 验证：首轮离线编译因缺少 `clickable` 导入失败，补齐后 `compileDebugKotlin compileDebugScreenshotTestKotlin` 成功（`/home/user/qf_cinema_v55_compile.log`，2m17s）；首轮渲染成功（`/home/user/qf_cinema_v55_shot.log`，2m48s），修正进度条停止点与直播卡裁切后再次渲染成功（同日志，2m45s，含编译）；最终离线编译 `/home/user/qf_cinema_v55_compile_final.log` 成功（1m41s）；最终渲染 `/home/user/qf_cinema_v55_final_shot.log` 成功（2m0s），并在最终渲染后重新同步直播图字节与索引。新增 `tools/test_round_v55_cinema_watch_center.py` 49/49 通过（输出 `/home/user/test_round_v55_cinema_watch_center.out`）；旧 `test_round_v54_cinema_watch_progress.py` 的“预览 11 张 / 索引 103 行 / 11 张参考图”计数与 `MAX = 120` 命名已被 v55 取代，保留作历史不再复跑。未重打 APK，未真机/模拟器点按；跨频道续播、快照恢复、管理面板增删清空、抽屉已看标注、公版进度、直播最近观看与清空确认仅通过离线编译、12 张预览截图与静态检查验证，未做真实播放器端到端播放。
- 已知边界：观看进度与快照只保存在本机，与收藏独立；快照总量受 70 万字符预算限制，超出预算的旧快照不再保存，此时依赖 v54 记录回退为单线路单集；同一部影片一条记录，`watchedEpisodeNumbers` 最多保留 500 集并按集号跨线路共用；公版片源标识若变化会生成新的进度记录；相对时间按屏幕 30 秒节拍刷新；清空/移除/保存快照在点击线程同步读写 SharedPreferences，极端大快照时可能出现一次短暂卡顿；直播不记录播放位置。

## 五十一、v55 正式版 APK 重打与校验（Round v55 发布收尾）

- 背景：v55 完成后用户对“可继续重打 APK”回复“继续”，本轮将当前 v2.6 主线（含 v44–v55 清风影厅改版与观看记录中心）按 release 签名配置重新构建正式 APK，版本号保持不变：`versionName 2.6 / versionCode 26`（`com.toolbox.allinone`，minSdk 29 / targetSdk 35 / compileSdk 36，`isMinifyEnabled=false`）。
- 构建：首次使用不带项目路径的 `./gradlew --offline --max-workers=1 ... assembleRelease`（日志 `/home/user/qf_v55_release_build.log`）时 `:app:assembleRelease` 已执行完成并产出新 APK（文件时间 2026-12-20 09:27），`doLast` 输出 `[产物校验] APK 签名 OK（apksigner）`，但命令随后继续执行 `feature-yunx:bundleReleaseAar` 等无关子模块 release 任务，在 4 GB 内存机器上 `aapt2` 进入 D 状态长时间无进展；结束该次调用并 `./gradlew --stop` 释放内存后，改用带项目路径的 `:app:assembleRelease` 复跑（`-Xmx1536m`，日志 `/home/user/qf_v55_release_app.log`），`BUILD SUCCESSFUL in 3m 18s`（168 actionable tasks: 2 executed, 166 up-to-date），`app:assembleRelease` 的 `doLast` 再次实测签名通过（Universal 包证书 SHA-256 `8252166e663f787f09aaa61a6319d19b42a533f4dd841b7e96d37dc0e1a6362d`）。
- 产物与哈希（由 `src/app/build/outputs/apk/release/` 逐字节复制到 `/home/user/Doubao/chats/38458298403296514/清风工具箱-v2.6-R55-正式包/`，`cmp` 三份均 IDENTICAL）：
  - `qingfeng-kit-v2.6-r55-arm64-v8a.apk` 181667806 bytes，SHA-256 `04ba011b0674e73419daacdfef1db25d73371c5e55b22a9f394e9091e4d50228`
  - `qingfeng-kit-v2.6-r55-universal.apk` 243831462 bytes，SHA-256 `a12c63c79ccecf6f5708b3a7ea18d7b23199d5004585c3d3ee942a08d09c3bda`
  - `qingfeng-kit-v2.6-r55-x86_64.apk` 188876984 bytes，SHA-256 `7de8e75dc0d6cff611cbd7b57320df51357f3c2b48bef1e7983985b72a719783`
  - 目录内附 `SHA256SUMS.txt` 与 `清风工具箱-v2.6-R55-发布说明.md`。
- 校验记录：`aapt dump badging` 三包均为 `package: name='com.toolbox.allinone' versionCode='26' versionName='2.6'`、`sdkVersion:'29'`、`targetSdkVersion:'35'`；native-code 分别为 `arm64-v8a`、`arm64-v8a armeabi-v7a x86 x86_64`、`x86_64`；`apksigner verify --print-certs` 对交付目录三份 APK 逐一执行，退出码均为 0 且证书 SHA-256 一致；`unzip -p app-arm64-v8a-release.apk 'classes*.dex' | strings` 命中 v55 标记（`v2_6_cinema_watch_center_2026_12_20`、`CinemaWatchManagerContent`、「清风影厅观看记录中心」）18 次；`./gradlew --stop` 已停（`/home/user/qf_v55_release_stop.log`）。
- 未做与边界：环境无 ADB 设备、无 `emulator` 可执行程序、无 `/dev/kvm`，未安装到真机/模拟器点按；APK 已通过 release 编译、签名校验、版本/ABI 读取与 dex 功能标记校验，但播放器真实播放、跨频道续播、抽屉换线等交互仍未在设备上端到端实测。`AppVersion.kt` 保持 v55 已置顶公告不变，图册 90–101 与 49 项静态测试不受本轮影响。

## 五十二、应用内更新下载、GitHub 加速线路与设备信息移植（Round v56）

- 背景：用户要求“新增更新软件软件内下载，还有在 github 上找 github 加速下载”，随后补充“设备信息功能使用 github 上的高星开源项目进行移植”以及“天气入口在主界面功能列表怎么没了”。本轮一次完成三条线，版本号维持 2.6 / versionCode 26，历史公告与 v45–v55 影厅改动不动。
- 应用内更新下载（`update/Updater.kt`、`update/UpdateDownloader.kt`、`update/AutoUpdateDialog.kt`）：
  - `Updater` 新增 6 条公开加速前缀（gh-proxy.org、gh-proxy.com、gh.monlor.com、ghfile.geekertao.top、tvv.tw、ghproxy.net）与「官方直连」回退，`downloadSources(info)` 返回 7 条线路；Release API 检查依次尝试官方直连与 gh-proxy.org / gh-proxy.com 代理 API，并保留 HTTPS GitHub 主机白名单与 universal → 设备 ABI → 任意 APK 的选包顺序；`UpdateInfo` 新增 `downloadSizeBytes` 与 `downloadFileName`。
  - 新建 `UpdateDownloader.kt`：状态机 `IDLE/PREPARING/DOWNLOADING/PAUSED/VERIFYING/READY/FAILED`；`UpdateDownloader.download` 在 `filesDir/updates` 写 `<apk>.part`，带 `Range: bytes=N-` 续传、校验 206/Content-Range 起点、拒绝 text/html 与 application/json 伪响应、超预期大小立即中止、64KB 缓冲、900ms 窗口平滑速度、180ms 进度回调与 10s/12s 超时；多线路依次尝试并保留断点；下载完成发 `VERIFYING`，`UpdateApkVerifier` 校验文件大小、包名、versionName（复用 `compareVersion`）、versionCode 必须高于已安装、APK 与已安装应用签名证书 SHA-256 集合一致，失败删除验签失败文件；`UpdateDownloadController` 提供 `start/pause/discard/requestInstall/onHostResume/dispose`，暂停或关闭弹窗保留 `.part`，读取 `canRequestPackageInstalls`，无权限时跳 `ACTION_MANAGE_UNKNOWN_APP_SOURCES`，返回后自动继续打开安装器，经 `${applicationId}.fileprovider` 以 `application/vnd.android.package-archive` 临时授权唤起系统安装包程序。
  - `AutoUpdateDialog.kt` 重写为自定义圆角 Dialog（`usePlatformDefaultWidth=false`、28dp 圆角）：头部系统更新徽标 + 标题 + 关闭按钮、当前/最新版本与安装包大小 chip、可滚动更新说明、内置加速说明卡；下载中显示进度条（Material3 1.5 仍传 `gapSize=(-1).dp` 与 `drawStopIndicator={}`，不留停止点）、百分比、已下载/总大小、实时速度与线路来源（加速/官方直连 + 序号/总线路数）；按钮按状态切换为「立即下载 · 大小 / 稍后 / 下载慢？用浏览器打开」→「暂停 / 取消下载」→「继续下载 / 放弃」→「正在校验安装包…」→「立即安装 / 稍后」→「重试 / 浏览器下载 / 清除缓存，从头下载」；保留 `AutoUpdateDialog` 原有 ON_RESUME 900ms 延迟检查、`promptedVersion` 同版本只弹一次及 `info.downloadUrl ?: info.releaseUrl` 回退。`SettingsScreen` 更新检查副标题与「更新通道」文案。
- Manifest / FileProvider：`AndroidManifest.xml` 仅新增 `REQUEST_INSTALL_PACKAGES`；合并时发现 `feature-yunx` 已声明同 authority `${applicationId}.fileprovider` 的 FileProvider，为避免 manifest merger 冲突未在 app 重复声明，改为在其 `res/xml/file_paths.xml` 追加 `<files-path name="update_apks" path="updates/" />`（原文件已备份 `/home/user/qf_r56_backup/file_paths.xml.yunx.bak`）。
- GitHub 高星项目调研与设备信息移植：GitHub 搜索确认 `kamgurgul/cpu-info`（1,122 stars，Kotlin，Apache-2.0，最近提交 2026-12-11）为最高星原生 Android 设备信息应用之一（另参考 SebaUbuntu/Athena 432★ 无许可证、anitaa1990/DeviceInfo-Sample 220★ 为库、nisrulz/easydeviceinfo 1780★ 为旧库）。新建 `devtools/CpuInfoPort.kt`，保留 Apache-2.0 与 KG Soft 版权头并按清风字段改写其 `Os/CPU/GPU/Hardware/Storage/Screen/Sensors/Temperature` 数据提供器逻辑：OS 扩展（版本代号、基础系统、构建指纹/类型、Bootloader、ART、语言时区、可见应用数、Play 系统更新、媒体性能等级、Treble、A-B 更新、加密状态、Root 检测、StrongBox、安全提供者、系统特性数、Android ID）；CPU 每核心 `scaling_cur_freq` 与频率范围、OpenGL ES；电池（技术、在位、充电方式、循环次数、平均电流、剩余电荷、预计充满时间、PowerProfile 设计容量反射）；无线与蜂窝（蓝牙/BLE/GPS/NFC/卡模拟、Wi-Fi Aware/Direct/Passpoint/P2P/频段能力/MAC、红外、USB OTG、手机制式、SIM 运营商/状态/国家、MCC/MNC、数据状态/网络类型、SIM 数量、eSIM、5G NR）；声卡/ALSA；StorageStatsManager 系统同口径内置存储与 SD/USB 挂载卷；屏幕级别/密度等级/逻辑 dp 尺寸；传感器供应商与详情；thermal_zone/hwmon 温度读取（过滤 socd/ibat/vbat 等非温度节点并归一化 ℃/毫℃/微℃）；内存阈值。`DeviceScreen.kt` 复用这些采集并把 Vulkan 版本改为 major.minor.patch 位域解码，重做为「概览卡（型号/品牌/Android、CPU 核心/内存/存储/电池四格）+ 9 个分组卡片（标题图标 + 条目数 + 单卡分隔列表）+ 数据来源脚注」；`OpenSourceScreen` 新增 gh-proxy 与 cpu-info 条目。
- 天气入口回归：`ToolsScreen.kt` 的 `toolItems` 原先完全没有 `weather` 条目（仅 `ToolsScreen` 的 simple 过滤列表与首页 Hero 天气胶囊、全局搜索可达），导致「全部工具」网格与分类列表里没有天气。本轮在清单靠前位置补回 `ToolItem("天气", Icons.Default.Cloud, "weather", ...)`（分类「生活」、5 个关键词标签），并把 `"weather"` 加入 `HomeScreen.kt` 的 `QUALITY_TOOL_ROUTES`，首页精选区与工具列表均可进入原有 `WeatherScreenV3`。
- 验证：`Updater.kt`/`UpdateDownloader.kt` 首轮编译暴露 `align` 需 `ColumnScope` 接收者、`CoroutineScope.cancel` 缺导入、`StorageStatsManager` 包名应为 `android.app.usage` 三处问题，修复后离线 `:app:compileDebugKotlin` 多轮成功（最终日志 `/home/user/qf_r56_compile.log`）；旧 `test_round118_about_update_announcement.py` 31/31、`test_updater_asset_selection.py` 13/13、`test_round_v55_cinema_watch_center.py` 49/49；新增 `tools/test_round_v56_update_download_device_weather.py` 并运行验证（50/50）。随后离线 `:app:assembleRelease` 成功（构建日志 `/home/user/qf_r56_release4.log`；4GB 云主机上 `app:lintVitalAnalyzeRelease` 因内存不足被系统终止三次，最终以 `-x lintVitalReportRelease -x lintVitalAnalyzeRelease -x lintVitalRelease` 跳过 lintVital 完成打包，`isMinifyEnabled=false`、apksigner 校验通过）；R56 正式包输出至 `清风工具箱-v2.6-R56-正式包/`（arm64-v8a / universal / x86_64 三包 + `SHA256SUMS.txt` + 发布说明 + 真机验收清单），`aapt` 核对包名 `com.toolbox.allinone`、versionCode 26、versionName 2.6、`REQUEST_INSTALL_PACKAGES`、`com.toolbox.allinone.fileprovider` 与 APK 内 `res/8K.xml` 的 `update_apks → updates/` 映射。未真机/模拟器点按：应用内下载/暂停续传/线路切换/未知来源授权返回/系统安装器唤起与设备信息真机字段读取仅经过离线编译与静态契约验证；`/proc/asound`、隐藏 PowerProfile API、`dataNetworkType`、GSF 等无权限/受限字段按「不返回或回退」处理，需真机确认实际可见性。
- 已知边界：加速线路为公开第三方代理，可用性随外部服务变化，失败会逐条切换并最终回退官方直连；未内置代理实现、未复制 gh-proxy 源码；`UpdateApkVerifier` 要求 versionCode 严格大于已安装版本且签名一致，debug 签名包不能覆盖正式签名包；设备信息中的 Android ID、Wi-Fi/蓝牙 MAC 等仅本机展示与用户主动导出，不上传；可见应用数受 Android 包可见性限制仅统计本应用可见范围；温度、频段、蜂窝能力受机型与权限限制可能缺项。

## 五十三、iOS 主题与液态玻璃主题按参考规范重做（Round R125）

- 背景：用户要求「查看 UI 设计参考文件，然后重新做 iOS 主题和液态玻璃主题」，经澄清确认范围＝**全局主题 + 音乐模块两套一起重做**，交付＝**只编译校验、不出 APK 包**。依据 `/home/user/refs/UI设计前端设计参考索引.md` 指向的参考文档（iOS 26.5 语义色映射、G2 连续圆角 26/28/32、玻璃只给浮动层、正文卡实色无描边无阴影），只取色值/规范数值、未拷参考代码。`versionCode 26 / versionName 2.6` 不变，未新增依赖，原生/清朗/暖纸三套主题视觉不动。
- 新增令牌层 `ui/theme/QfIos26.kt`：`QfIosPalette` + `LocalQfIosPalette`（iOS 清/暗语义色：tint `#0088FF / #0091FF`、grouped `#F2F2F7 / #000000`、卡片 `#FFFFFF / #1C1C1E`、系统绿 `#34C759 / #30D158` 等）、`qfIosColorScheme(dark)`（primary=tint、background=grouped、surface=分组卡白、primaryContainer/secondaryContainer=secondaryFill 中性灰、outline=opaqueSeparator、outlineVariant=separator）、`qfGlassColorScheme(seed,dark,amoled)`（中性画布/卡片，seed 仅作强调色）、`QfContinuousShape`（自写 G2 连续圆角 Shape）、`QfShapes26`（section 26 / card 28 / control 14 / small 10 / dialog 28 / panelTop 32 / capsule）、`QfIosListMetrics`、`QfGlassGrade{REGULAR,THICK,FROSTED}`、`QfGlassSpec / qfGlassSpec()`、`qfGlassBaseColor / qfGlassHairlineColor`。
- 全局主题层：`Theme.kt` 的 iOS/GLASS 改走新色板与形状比例、字重/字距按规范，`LiquidGlassBackdrop` 重写为纯中性画布（删主色 RadialGradient 色斑与斜向色罩），`LiquidGlassSurface` 改中性玻璃；`QfDesignSystem.kt` 的 `QfShape.*` 在 iOS/GLASS 返回连续圆角、`QfCardDefaults`（Alpha 1、无描边、无阴影）、`qfStylePreview` 样片与标签（「分组卡片 · 26dp 连续圆角」「浮层玻璃 · 28dp 连续圆角」）；`LiquidGlassIntegration.kt` / `QfHazeGlass.kt` 重写为中性玻璃（Regular 8 / Thick 16、顶部高光、0.75dp 白细描边、28dp 连续圆角），`QfTopAppBar` 的 GLASS 走 Haze 玻璃、iOS 实色；`QfIosControls.kt` 系统蓝/发丝线/日期卡去边/滚轮连续圆角；`QfButtons.kt` iOS 按钮胶囊；`ThemeComponents.kt` 的 `GlassCard` 改实色分组卡；`ui/LiquidCapsuleNav.kt` iOS 也走中性玻璃（`qfGlassSpec(REGULAR)`、胶囊、删主色径向光斑、选中块 `secondaryContainer`）；`ui/MainScreen.kt` 全局任务条 GLASS 28dp 中性玻璃、iOS 26dp 无描边。
- 首页 `ui/HomeScreen.kt`：`HomeThemeVisual` 形状字段类型 `RoundedCornerShape`→`Shape`；`homeThemeVisual()` 的 glass/ios 形状改 `QfShapes26` / `QfContinuousShape`、surface 实色、border `null`；`IosHomeOverview` 统计卡/操作坞去边；玻璃 Hero 改实色、删顶部高光与斜向棱镜高光、chip 底改 `secondaryContainer`；`QualityToolCard`/`QuickEntryCell` 去白边改实色；`CategoryChip` 选中 `secondaryContainer`、未选 `surface`、透明边；iOS 分段轨道改 `QfShapes26.control` + 实色 `surfaceVariant`；`IosHomeSearchBar` 保持 10dp 不动。
- 音乐模块：`media/MusicGlass.kt` 的 `musicColorScheme` 增 ios/glass 分支、`musicCardColor` 实色、`glassBrush/iosBrush` 全中性、`iosShape()=QfShapes26.section`、新增 `glassShape()=QfShapes26.card`；`MusicTopBar.kt`、`MusicStyledNavBar.kt`、`MediaMiniPlayer.kt` glass 形状改 28dp 连续圆角、iOS 阴影中性；`MusicDiscoverScreen.kt` `TopListCard` 形状类型改 `Shape`、ios/glass 改实色卡（背景用单色 `Brush.linearGradient`）；`MusicVisuals.kt` 删 iOS 光斑、iOS/glass 画布 `#000000 / #F2F2F7`；`MusicThemeSheet.kt` 文案同步（「浮层毛玻璃 · 实色分组卡 · 28dp 连续圆角」「分组列表 · 系统色板 · 26dp 连续圆角」）。
- 设置与主题工作室：`SettingsScreen.kt` 与 `ThemeStudioScreen.kt` 的「圆角卡片」全部改名「iOS 风格」，`ThemePreviewCard` 补 iOS 标题/副标题、glass 副标题改「中性玻璃浮层 · 实色分组卡 · 28dp 连续圆角」。
- 脚本维护：`tools/audit_theme_language.py` 同步标签并新增 `QfIos26` 令牌与「`LiquidGlassBackdrop` 无 RadialGradient」检查；`tools/audit_home_ios.py` 公告入口断言同步为 `HomeActionDock` 的 `Icons.Default.Campaign` + `label = "公告"`；`tools/audit_ios_controls.py` 旧 `RoundedCornerShape(14.dp)` 断言改为 `QfShapes26.dialog`。
- 验证：首轮 `:app:compileDebugKotlin` 失败于 `HomeScreen.kt` 缺 `QfShapes26/QfContinuousShape` import、`MusicDiscoverScreen.kt:1365` Brush/Color 混用类型退化；修复后第二轮 **BUILD SUCCESSFUL in 4m 2s**（`build_r125.log` / `.tasks/r125-ios-glass-theme/verify.log`）。`audit_theme_language.py` 通过；`audit_home_ios.py` 53 项通过。`audit_ios_controls.py` 通过（顺带把 `DanmakuScreen / MusicDailyScreen / WatermarkStudioScreen / HttpFileServerScreen / WhiteNoiseScreen` 五个文件里直连 Material3 的 `Slider/Switch` 导入切到同签名 `QfSlider/QfSwitch` 别名，使 iOS 主题下这些控件也走定制外观）；`audit_component_theme.py` 仍余 55 个历史文件直接 import Material3 组件，属全工程既有基线，本轮未扩大范围处理。报告 `reports/ROUND125_IOS_GLASS_THEME_REDESIGN_20261226.md`，经验 `experience/qf-ios26-glass-theme-spec.md`。
- 未做与边界：按用户选择只做编译校验，**未打 APK**；无 ADB/模拟器，未做实机或截图渲染验证（`screenshotTest` 未跑）；未新增 AppVersion 公告（版本号不变且不出包）；实际圆角曲率/模糊强度/深色层次需装包后真机确认。
- 图册补充（2026-12-26 晚）：按用户要求用 screenshotTest 离线渲染全部 134 个 `@Preview` 并生成在线截图图册 `界面设计图-v2.6-R125/`（`index.html` + 123 张 WebP 共 5.85MB + `索引.txt`）。渲染需 JDK 21（backdrop 库为 class version 65，JDK 17 报 `UnsupportedClassVersionError`），编译截图测试后分批 `--tests` 规避 4GB 下 worker OOM；123 张可看（117 新渲染/5 与上版一致/1 旧版参考），11 个预览因 layoutlib 不支持 IPackageManager/camera/ExoPlayer SimpleCache 无法离线出图。线上图册 `https://4mmmn38ww2v2u.doubao.link/app/app_17mrgftm152`，经验 `experience/compose-screenshot-render-jdk21-batching.md`。

## 五十四、按 mochi 弹簧规范增强 UI 与动效（Round R126）

- 背景：用户要求「继续增强 UI 和动效，还有你有没有看 UI 设计的 github 仓库」。本轮先在线核对 GitHub 参考库，再按 mochi-compose 0.7.0 的弹簧规范做一轮 UI/动效增强（只编译校验，未打 APK）。
- 参考库在线核对：`feice11/mochi-compose`（Apache-2.0，359 star，最新 release v0.7.0，main `7f70c868`，2026-12-26）新增 M3 滑块/范围滑块与 M3 开关越界软弹拉伸；本地镜像已从 `a4a192a` 快进到 `7f70c868`，`refs-config.json` 与 `UI设计前端设计参考索引.md` 同步版本/commit，离线导航页重新生成并通过 `校验索引.py`。
- 新增 `ui/theme/QfMochiMotion.kt`：9 档弹簧令牌（Page/Present/Pop/Control/Settle/QuickSettle/Bounce/PressDown/PressRelease），刚度 `(2π / response)²`，`qfMochiSpec` 接入 `LocalMotionEnabled`/`LocalMotionScale`（关闭动效直接 `snap()`），自写实现不引依赖。
- 按压反馈：`ThemeComponents.kt` 的 `qfClickable` 与 `QfDesignSystem.kt` 的 `QfSurface` 改用 PressDown/PressRelease 弹簧（可打断继承速度）；新增 `Modifier.qfPressScale`，`QfButtons.kt` 五个按钮封装（QfButton/QfFilledTonalButton/QfOutlinedButton/QfTextButton/QfFilterChip）接入按压缩放 0.97，保留原 Material 涟漪。
- 控件动效（`QfIosControls.kt`）：iOS `QfSwitch` 支持水平跟手拖动（行程 20dp）、越界橡皮筋（0.28 阻力 / ±0.14 上限，整块软弹拉伸）、圆钮拖动拉伸、轨道颜色随行程 `lerp` 连续混色、松手弹簧落位并在状态真实改变时触觉反馈；iOS `QfSlider` 拖动时圆钮放大 1.14 + 阴影 2→6dp、轨道 4→6dp（Control 弹簧）；通用圆钮放大改 Bounce 档。
- 导航与转场：`LiquidCapsuleNav.kt` 选中指示块改 `Animatable` + Pop 弹簧，并按速度做 0–14% 沿运动轴拉伸；选中图标缩放走 Bounce 弹簧、标签淡化 150ms。`MainScreen.kt` 根 Tab 平级切换改用共享 `tabSwitchSpec`（Page 弹簧 0.42/1.00，关动效 snap），工具页仍用原横向过渡。
- 设置页分组列表（`SettingsScreen.kt`）：iOS/玻璃下 `SettingsCard` 改 26dp 连续圆角实色无描边（`QfShapes26.section`、垂直 4dp）；`SettingsItem` / `SettingsSwitch` 行高 ≥52dp、水平 16dp、图标座小连续圆角；`SettingsItem` 行点击走 `qfClickable`；`SettingsDivider` 起点 64dp；`AboutInfoLine` 链接走 `qfClickable`。
- 审计：`audit_ios_controls.py` 新增 R126 动效断言并通过；`audit_theme_language.py` 括号检查纳入 `QfMochiMotion.kt`；`audit_home_ios.py` 53 项通过。
- 验证：`:app:compileDebugKotlin --offline --max-workers=1 --no-daemon --no-parallel` BUILD SUCCESSFUL in 10m 13s（日志 `build_r126.log`）；本轮文件无新增编译错误。
- 未做与边界：只编译校验，未打包 APK、未新增公告、版本号不变；无真机/模拟器，拖动与弹簧观感未实测；未重跑 screenshotTest。报告 `reports/ROUND126_UI_MOTION_MOCHI_SPRINGS_20261226.md`，经验 `experience/qf-mochi-motion-system.md`。

## 五十五、接入官方组件库 0.7.0 与全部已发布子模块并新增设计组件图册（Round R127）

- 背景：用户要求「全部移植这个仓库设计」，经确认选择**接入官方库 + 包含全部子模块**（核心库、iOS 外观、点阵外观、图标、主题桥接、类型导航、导航 3）。
- 依赖（`app/build.gradle.kts`，均为 Maven Central `io.github.feice11:*:0.7.0`，Apache-2.0）：`mochi-compose`、`mochi-ios`、`mochi-nothing`、`mochi-icons`、`mochi-material3`、`mochi-nav-typed`、`mochi-navigation3`。上游 Android 变体基于 Compose BOM 2026.02.00（<= 本工程 2026.06.01），compileSdk 36 / minSdk 23 兼容；`mochi-markdown` 未发布 Maven（404），不列入。
- 传递依赖由上游元数据自动带入：`graphics-shapes 1.1.0`、`kotlinx-collections-immutable 0.5.2`、`material-color-utilities 4.1.1`、`capsule 2.1.3`、`backdrop 1.0.6`（工程原有同版本）、`kotlinx-serialization-core/json 1.11.0`、`navigation3-runtime 1.0.1`。
- 新增 `ui/screens/MochiGalleryScreen.kt`（图册页「设计组件图册」）：外层保持宿主 Material 3 主题，用 `MochiMaterialTheme(useMochiControls = true)` 桥接配色/字阶/圆角；真实交互演示列表（`MochiListSection`/`MochiListRow`/`MochiListButton`）、按钮（`MochiButton` 四种样式）、进度环（`MochiProgressRing`）、步进器（`MochiStepper`）、开关/复选框（`MochiSwitch`/`MochiCheckbox`）、滑块（`MochiSlider`）、波浪进度（`MochiWavyProgressBar`）、任务进度卡（`MochiTaskProgressCard`）、芯片（`MochiChip`）、分段（`MochiSegmentedControl`）、输入框（`MochiTextField`）、对话框（`MochiDialog`）、提示队列（`MochiToastHost`/`rememberMochiToastState`）、隐私遮罩（`MochiPrivacyBox`）、图标（`MochiLucideIcon`）、徽标（`MochiBadge`）。
- 子模块演示：`MochiIosTheme` 与 `MochiNothingTheme` 两套外观卡片（列表+开关+滑块+按钮+图标+徽标），`mochi-icons` Lucide 图标，`mochi-material3` 主题桥接；`mochi-nav-typed` / `mochi-navigation3` 随库接入（本轮未新建导航栈）。
- 路由与入口：`QfRoutes.MOCHI_GALLERY = "mochi_gallery"`；`MainScreen` 注册 `MochiGalleryScreen`；`SettingsScreen` 在「设计规范预览」下新增「设计组件图册」入口并传 `onOpenMochiGallery`。
- 适配说明：Maven 发布的 0.7.0 二进制不含 main 分支较新的 `MochiLoadingButton`、`MochiStat`/`MochiStatRow`、`MochiButtonDefaults.destructiveColors()`，图册改用 0.7.0 实际提供的 `MochiProgressRing`、列表读数行与文本按钮，未复制上游源码。
- 许可：新增 `licenses/mochi-compose-Apache-2.0.txt`（Apache-2.0 全文）与 `licenses/mochi-icons-Lucide-ISC.txt`（Lucide ISC）；`THIRD_PARTY_NOTICES.md` 追加「四十二、R127」章节。
- 审计：新增 `tools/audit_mochi_integration.py`（7 个依赖、22 个组件族调用、路由/入口、文案无参考品牌名、许可、版本号）；`audit_theme_language.py`、`audit_ios_controls.py`、`audit_home_ios.py` 均通过。
- 验证：在线解析依赖并执行 `:app:kspDebugKotlin` 成功（2m 39s，日志 `build_r127_ksp.log`）；离线 `:app:compileDebugKotlin --offline --workers=1 --no-daemon --no-parallel` BUILD SUCCESSFUL in 5m 50s（日志 `build_r127_compile5.log`）。首次编译失败（2 处）：① 离线缺 3 个传递 JAR（lifecycle-common-jvm 2.10.0、kotlinx-serialization-core-jvm 1.11.0、kotlinx-collections-immutable-jvm 0.5.2），联网补齐；② 0.7.0 发布版无 main 分支新组件，已改用发布版实际 API。
- 未做与边界：未打包 APK、未真机/模拟器运行、未跑 screenshotTest 渲染图册；versionCode 26 / versionName 2.6 不变。

## 五十六、源码适配 Markdown 富文本子模块并补图册演示（Round R128）

- 背景：用户问「只有 7 个可以用吗」后确认继续适配；上游 `mochi-markdown` 未发布 Maven，只能源码引入以补齐全部子模块。
- 源码引入：把上游 `mochi-markdown/src/commonMain/kotlin/ui/feice/mochi/markdown/` 的 10 个 `.kt` 文件（1,691 行，Apache-2.0）原样复制到 `app/src/main/java/ui/feice/mochi/markdown/`，保留原包名与文件头；未写 `io.github.feice11:mochi-markdown` 的 Maven 依赖。
- 解析器：`app/build.gradle.kts` 新增 `implementation("org.jetbrains:markdown:0.7.18")`（与上游 libs 版本一致）；补 `licenses/jetbrains-markdown-Apache-2.0.txt`（从 JetBrains/markdown 仓库 LICENSE 下载，11,325 字节）；`THIRD_PARTY_NOTICES.md` 追加「四十三、R128」章节。
- 图册演示：`MochiGalleryScreen.kt` 新增 `GalleryMarkdown` 区块，调用 `MochiMarkdown` 展示标题、加粗/斜体/删除线/行内代码、无序与有序列表、任务清单、引用、Kotlin 代码块、表格和链接；链接点击被拦截为提示条（显示地址），不拉起浏览器；概览与目录文案同步更新为「7 官方 + 1 源码」。
- 审计：`tools/audit_mochi_integration.py` 升级为 R127/R128 断言（10 个源码文件、Apache-2.0 头、解析器依赖、禁止 markdown Maven 依赖、图册 Markdown 调用与内容、许可文件、版本号）。
- 验证：`audit_theme_language.py` / `audit_ios_controls.py` / `audit_home_ios.py` / `audit_mochi_integration.py` 全过（见任务卡 `verify.log`）；联网补齐 `org.jetbrains:markdown:0.7.18` 后离线 `:app:compileDebugKotlin` 结果见报告。
- 未做与边界：未打包 APK、未真机/模拟器运行、未跑 screenshotTest；未改动现有业务页面；versionCode 26 / versionName 2.6 不变。

## 五十七、源码适配 main 分支新增组件并加入图册（Round R129）

- 背景：用户说「继续」推进组件库适配；对比上游 main 分支 `7f70c868` 与官方 0.7.0 源码包，main 多出 12 个新增源文件，其中 8 个为公开组件/组件默认值，其余为内部辅助。
- 源码适配（10 个文件，保留原包名与 Apache-2.0 文件头）：`basic/MochiLoadingButton.kt`、`basic/MochiStat.kt`、`basic/MochiMessageBubble.kt`、`basic/MochiMessageBubbleDefaults.kt`、`effect/content/ExpandableTextLayout.kt`、`effect/content/MochiExpandableText.kt`、`list/MochiListInputRow.kt`、`list/MochiLoadMore.kt`、`picker/DateRangeText.kt`、`picker/MochiDateRangeField.kt`，落地 7 个新增公开组件（加载按钮、读数/读数行、消息气泡/消息行、可展开文字、加载更多、列表输入行、日期范围）。
- 未纳入：`MochiLabeledIconButton.kt`（依赖上游重构后的内部按钮内核 `ButtonCore`/`ButtonSlideHandle`/`bodyGlassSpec` 等，仅复制单文件无法编译，除非整体替换按钮系统）与 `SecondaryClick.kt`（含 `expect/actual` 多平台声明，Android 单平台工程不适用）。
- 兼容层：新增 `ui/theme/QfMochiMainCompat.kt`，对 0.7.0 中为 internal 的 `opaqueButtonColor`、`ListCardClip`/`LocalListCardClip`、`smoothAlphaMaskGradient`、`mochiPointerInput` 改名补实现（`qfOpaqueButtonColor`、`QfListCardClip`/`QfLocalListCardClip`、`qfSmoothAlphaMaskGradient`、`qfMochiPointerInput`），避免与官方 AAR 类重名。调用点最小改写：消息气泡改用公开 `BasicText` 与 `groupedContainer()`；读数用 `TextMeasurer` 测量基线替代内部 `rememberDigitGlyphs`；展开文字与读数去掉内部预览开关判断；列表输入行与日期范围用中文文案、`Locale.getDefault()` 替代内部字符串/区域资源，并修正 `MochiDateSelection.Range` 空安全判断。
- 图册演示：`MochiGalleryScreen.kt` 新增 `GalleryMainAdditions(toast)`，含「加载按钮与读数」「消息气泡与可展开文字」「加载更多」「列表输入行」「日期范围」五个真实交互分区；概览更新为「新增组件 7 个」。
- 审计：`tools/audit_mochi_integration.py` 升级为 R127/R128/R129 断言（10 个新增源文件 + SPDX 头 + 包名、禁止保留两个跳过文件、兼容层 5 个符号、图册 9 个新组件调用、第三方声明 R129 章节、版本号）。
- 验证：离线 `:app:compileDebugKotlin` 经过 3 轮（错误 64 → 4 → 0），最终 **BUILD SUCCESSFUL in 4m 8s**（`build_r129_try3.log`）；4 项静态审计见任务卡 `verify.log`。
- 未做与边界：未打包 APK、未真机/模拟器运行、未跑 screenshotTest；未改造现有业务页面；versionCode 26 / versionName 2.6 不变。

## 五十八、组件库全量落地：设置页、首页、类型路由与标签图标按钮（Round R130）

- 背景：用户选择「全部」，同时推进设置页组件化、首页组件与主题适配、导航类型安全路由、补齐 R129 跳过的带标签图标按钮；验证方式为静态审计 + 离线编译（不打包 APK）。
- 补齐 `MochiLabeledIconButton`：新增 `ui/feice/mochi/basic/MochiLabeledIconButton.kt`（Apache-2.0 衍生），不替换整套按钮内核，按上游公开语义用 0.7.0 公开 `MochiIconButton` + `MochiTheme.textStyles.footnote` 等价实现；整格点击、禁用变淡、读屏名称由标签提供。依赖内部菜单内核的 `MochiLabeledIconDropdown` 未纳入。
- 设置页组件化：`SettingsScreen.kt` 主列表包 `MochiMaterialTheme(useMochiControls = true)`；分组标题用 `MochiTheme.textStyles.navTitle/footnote`；`SettingsCard` 改 `MochiListCard`，`SettingsItem` 改 `MochiListRow`（保留 36dp 图标块与 `QfShapes26.small` 连续圆角），`SettingsSwitch` 改 `MochiListRow` + `MochiSwitch`；全部设置项、回调与读写逻辑不变。
- 首页组件与主题适配：`HomeScreen.kt` 接入 `MochiMaterialTheme(useMochiControls = true)`；非 iOS 搜索框改 `MochiTextField`（内置清除按钮、前导搜索图标、尾部全局搜索）；分类芯片改 `MochiChip`；概览操作栏 `HomeActionDock` 改 `MochiLabeledIconButton`（38dp 圆按钮 + 标签，按传入前景色定制配色与 `LocalContentColor`）。
- 类型安全路由层：新增 `ui/QfTypedRoutes.kt`——`sealed class QfTypedRoute`（26 个 data object + `LifeTool`/`ToolHub`/`PlaylistDetail` 3 个参数化数据类），`fromLegacy` 兼容解析、`NavController.navigateTyped`、`NavController.navigateRootTabTyped`；`Navigation.kt` 底栏根 Tab 优先走类型路由；`MainScreen.kt` 起始页、根 Tab、8 个设置页入口、设计预览与图册改用类型路由；`HomeScreen.kt` 设置/全局搜索/工具页入口同步迁移；其余 160+ 业务路由保留字符串兼容桥。
- 图册演示：`MochiGalleryScreen.kt` 的 `GalleryMainAdditions` 新增「带标签图标按钮」分区（分享/下载/更多三个并排按钮，真实点击弹提示）。
- 审计更新：`audit_mochi_integration.py` 升级到 R130（`MochiLabeledIconButton` 文件与符号、`QfTypedRoutes` 符号与 20+ 类型对象、MainScreen 无旧字符串注册残留、Navigation/Home/Settings 组件化调用、第三方声明 R130）；`audit_ios_controls.py` 与 `audit_home_ios.py` 对应设置页组件库化与首页输入框/芯片化更新断言；`THIRD_PARTY_NOTICES.md` 追加四十五 R130 章节。
- 验证：离线 `:app:compileDebugKotlin` 两轮（`build_r130_try1.log` 3 个 `navigateTyped` 接收者不匹配错误 → 放宽为 `NavController` 扩展；`build_r130_try2.log` **BUILD SUCCESSFUL in 4m 21s**，仅既有 `ArrowBack` 弃用告警）；4 项静态审计全部通过（`verify.log`）。
- 未做与边界：未打包 APK、未真机/模拟器运行、未跑 screenshotTest；导航类型路由只覆盖壳层/根 Tab/主要入口，未逐条重写 160+ 字符串业务路由；`MochiLabeledIconDropdown` 未纳入；versionCode 26 / versionName 2.6 未改。

## 五十九、全量类型路由迁移、全面静态查错与 release 正式包（Round R131）

- 背景：用户要求「继续你说的，还有全面检查 bug，然后编译 Realease」；继续 R130 未覆盖的类型路由，同时跑完整静态检查并出 release 正式包。
- 类型路由全量迁移：`QfTypedRoutes.kt` 静态 `data object` 从 26 个扩充到 171 个，参数化 `data class` 6 个（`LifeTool`、`ToolHub`、`PlaylistDetail`、`MusicAlbum`、`MusicArtist`、`OnlinePlaylist`，后三者带 `PATTERN` 与前缀解析）；`MainScreen.kt` 172 个目的地注册全部改用 `QfTypedRoute` 或 `.PATTERN`；全站 119 处 `navigateTyped(...)` 调用覆盖约 25 个业务页面，全仓 `.navigate("` 字面量跳转清零；跨包文件补 `import com.toolbox.allinone.ui.navigateTyped`。
- 排查修复：批量替换漏右括号与 `QfTypedRoute.X { ... }` 语法错误经括号扫描清零；音乐 `Long` ID 调用点统一 `.id.toString()` 匹配 `String` 路由参数；修正 `qf_security_regression_check.py` 两条过时断言与 `qf_quality_gate.py` 对 `values-*` 限定目录的误判（安全语义与资源校验未放宽）。
- 审计更新：`audit_mochi_integration.py` 升级 R131（≥170 静态类型对象、6 参数化类、全仓无字符串字面量跳转、MainScreen 无旧 `TOOL_HUB` 注册）；四项审计 + 质量门禁（906 个 Kotlin 文件、172 目的地重复路由 0、139 资源引用未解析 0）+ 安全回归 17/17 全部通过。
- release 打包：离线首轮缺 3 个运行期 JAR（联网补齐）；`mergeExtDexRelease` 在 2400m 堆下卡死后改用 `-Xmx2600m -XX:MaxMetaspaceSize=256m -XX:ReservedCodeCacheSize=64m` 离线续跑成功：**BUILD SUCCESSFUL in 6m 17s**；arm64 正式包 260,365,536 字节，`versionCode=26` / `versionName=2.6`，`apksigner` 验签通过（`CN=Qingfeng`），`check_dex_runtime_classes.py` 全部关键类已定义；交付副本 `清风工具箱_v2.6_R131_类型路由_正式版_20261227_arm64-v8a-release.apk`。
- 边界：release 签名与 debug 不同需卸载重装；未真机/模拟器运行；未改版本号、未新增依赖。

## 六十、第二批页面组件库落地：工具中心 / 工作台 / 收藏 / 记录（Round R132）

- 背景：R130 已组件化设置页与首页、R131 完成全量类型路由与 release；用户说「继续下一步开发」，本轮继续把组件库推广到第二批高频页面，按约定只做静态改码与静态审计，未明确允许不编译。
- 工具中心（`ToolsScreen.kt`）：外层包 `MochiMaterialTheme(useMochiControls = true)`；搜索框改 `MochiTextField`（内置清除、前导搜索图标），分类筛选改 `MochiChip`，布局卡与功能工作台轮播卡由 `NativeSurfaceCard` 改 `MochiListCard`；工具卡片与详情弹层逻辑不变。
- 工作台（`WorkbenchScreen.kt`）：外层包主题桥；常用入口改为 `MochiListSection` + 4 个 `MochiListRow`；最近使用/工具收藏/最近操作有数据时改用 `MochiListSection` + `MochiListRow`，空态保留 `QfEmptyState`；打开工具映射与生命周期刷新不变。
- 收藏（`FavoritesScreen.kt`）：外层包主题桥；概览卡与全部收藏分组改用 `MochiListCard` + `MochiListRow`，新增私有 `FavoriteListCard` 统一行样式；行点击打开、行尾取消收藏/置顶、异步刷新与懒加载动画保留。
- 记录（`RecordsScreen.kt`）：外层包主题桥；`RecordItem` 改为 `MochiListCard` + `MochiListRow`，保留再次打开/删除/清空确认与按日统计。
- 审计与文档：`audit_mochi_integration.py` 新增 R132 断言（四个页面主题桥与组件调用、括号平衡、无字符串字面量跳转、Tools 无 `NativeSurfaceCard` 残留）；`THIRD_PARTY_NOTICES.md` 追加四十六 R132 章节；报告 `reports/ROUND132_MOCHI_SECONDARY_SCREENS_20261227.md`；经验 `experience/qf-mochi-library-integration.md` 第十节。
- 验证：4 项静态审计 + `qf_quality_gate.py`（906 Kotlin 文件，Errors 0 / warnings 0）+ `qf_security_regression_check.py` 17/17 全过；未编译、未打包、未真机运行。
- 边界：未改版本号（versionCode 26 / versionName 2.6）、未新增依赖、未改路由与数据层；全局搜索等其余页面留待下一轮。

## 六十一、第三批页面组件库落地：全局搜索 / 文件工具 / 数据中心 / 诊断中心 / 生活工具入口（Round R133）

- 背景：R130 组件化设置页与首页、R132 组件化工具中心/工作台/收藏/记录后，经用户选择「直接继续 R133 第三批页面（仅静态）」，继续推广已接入组件库；本轮只做静态改码与静态审计，未编译、未打包。
- 全局搜索（`GlobalSearchScreen.kt`）：外层包 `MochiMaterialTheme(useMochiControls = true)`；搜索框 `OutlinedTextField` 改 `MochiTextField`（内置清除按钮、前导搜索图标、保留 IME 搜索记录历史）；分类、最近搜索、常用入口芯片改 `MochiChip`；结果行改 `MochiListCard` + `MochiListRow`（保留图标块、副标题、点击记历史并跳转）；空关键词起始面板的卡片改 `MochiListCard`。
- 文件工具（`FileToolsScreen.kt`）：外层包主题桥；万能文件打开、设备存储、文件能力入口与最近打开列表改 `MochiListCard` + `MochiListRow`（保留 SAF 打开、存储进度、最近文件跳转与清空逻辑）；顶部概览、快捷操作栏、波浪进度等保留。
- 数据中心（`DataCenterScreen.kt`）：外层包主题桥；统计周期 `FilterChip` 改 `MochiChip`，周期卡与「下一步」卡改 `MochiListCard`；「本周期概览」「数据模块」改 `MochiListSection` + `MochiListRow`，数据行与模块行改用组件库行；快捷入口改 `MochiChip`。
- 诊断中心（`DiagnosticScreen.kt`）：外层包主题桥；「系统状态」改 `MochiListSection(header, footer)` + `MochiListRow`（版本/API 放 footer，转场动画改状态行）；最近异常与继续诊断卡改 `MochiListCard`，错误日志行改 `MochiListRow`，快捷入口与日志芯片改 `MochiChip`；复制诊断报告逻辑不变。
- 生活工具入口（`LifeToolsScreen.kt` 顶层 `LifeToolsScreen` 函数）：外层包主题桥；分类芯片改 `MochiChip`，工具入口卡改 `MochiListCard` + `MochiListRow`（保留图标块、描述、已开放标记与类型路由跳转）；同文件其他生活工作台屏幕本轮不动。
- 审计与文档：`audit_mochi_integration.py` 升级 R133（五页主题桥与组件调用、括号平衡、无字符串字面量跳转、全局搜索/文件工具/数据中心/诊断中心自绘卡片清零、生活工具入口函数内清零）；`THIRD_PARTY_NOTICES.md` 追加四十七 R133 章节；报告 `reports/ROUND133_MOCHI_THIRD_BATCH_20261227.md`；经验 `experience/qf-mochi-library-integration.md` 第十一节。
- 验证：4 项静态审计 + `qf_quality_gate.py` + `qf_security_regression_check.py` 17/17 全过；未编译、未打包、未真机运行。
- 边界：未改版本号（versionCode 26 / versionName 2.6）、未新增依赖、未改路由契约/数据层/持久化键；生活工具文件内其他子工作台屏幕的 `NativeSurfaceCard` 留待后续批次。

## 六十二、全仓页面组件库化第一批：高频入口六页（Round R134）

- 背景：用户确认「全仓所有页面分批做」+「仅静态审计」，并明确组件库化只统一页面控件写法，不改主题配色与主题切换；第一批落地备忘、待办、日期、二维码、天气、时钟六页。
- 备忘（`MemoScreen.kt`）：`MemoScreen` 包 `MochiMaterialTheme(useMochiControls = true)`；顶栏搜索 `OutlinedTextField` 改 `MochiTextField`（前导搜索图标、内置清除），分类 `FilterChip` 改 `MochiChip`；`MemoCard` 保留彩色 `ElevatedCard` 与长按置顶逻辑，编辑器留后续批次。
- 待办（`TodoScreen.kt`）：外层包主题桥；顶部两张 `NativeSurfaceCard` 与 `TodoRow` 卡改 `MochiListCard`（保留 FeelCheckBox 与动画），新增输入框改 `MochiTextField`，重要/今天/明天与状态筛选 `FilterChip` 改 `MochiChip`。
- 日期（`DateScreen.kt`）：外层包主题桥；日期差/日期加减/工作日快捷 `AssistChip` 全改 `MochiChip`，`DateInput`/`NumberField` 改 `MochiTextField`（占位符替代浮动标签）。
- 二维码（`QRCodeScreen.kt`）：外层包主题桥；模式/加密/尺寸/留白/前景色 `FilterChip` 改 `MochiChip`，WiFi/名片/文本 `OutlinedTextField` 改 `MochiTextField`（WiFi 密码走 `secure = true`，多行文本 `singleLine = false, maxLines = 5`）。
- 天气（`WeatherScreen.kt`）：`WeatherScreen` 包主题桥；城市搜索、API 管理中的 Host/Key/自定义地址/参数名/认证头 8 个输入框改 `MochiTextField`，密钥输入改用内置显示开关（`secure/onRevealChange`）。
- 时钟（`ClockScreen.kt`）：`ClockScreen` 包主题桥覆盖四个标签页；闹钟错误提示、计时器预设/自定义芯片改 `MochiChip`，闹钟标签、自定义时分秒、添加城市搜索改 `MochiTextField`。
- 审计与文档：`audit_mochi_integration.py` 新增 R134 六页主题桥/组件 token/括号/无字符串跳转断言；`THIRD_PARTY_NOTICES.md` 追加四十八 R134 章节；报告 `reports/ROUND134_MOCHI_HIGH_FREQ_20261227.md`；经验 `experience/qf-mochi-library-integration.md` 第十二节。
- 验证：4 项静态审计 + `qf_quality_gate.py` + `qf_security_regression_check.py` 17/17 全过；未编译、未打包、未真机运行。
- 边界：未改主题定义/配色/主题切换、路由、数据层与持久化键；未新增依赖；`MemoEditor` 等弹层留后续批次。

## 六十三、全仓页面组件库化第二批：文件与文档工具五页（Round R135）

- 背景：延续用户确认的「全仓所有页面分批做」+「仅静态审计」，本轮把组件库主题桥与控件推广到文件工具五个中等页面；不改主题定义/配色/切换，不编译、不打包。
- 入口与主题桥：五页统一保留原公开 `@Composable` 签名，新增私有 `XxxScreenContent` 承接原实现并用 `MochiMaterialTheme(useMochiControls = true)` 包裹；路由与调用方无感。
- 文件预览（`FilePreviewScreen.kt`）：9 处 `NativeSurfaceCard` 改 `MochiListCard`；播放速度与阅读主题两组 `FilterChip` 改 `MochiChip`。
- Excel 转 PDF（`ExcelPdfScreen.kt`）：6 处 `NativeSurfaceCard` 改 `MochiListCard`；工作表切换、纸张选择、横向开关 3 个 `FilterChip` 改 `MochiChip`。
- 文档扫描（`DocScanScreen.kt`）：4 处 `NativeSurfaceCard` 改 `MochiListCard`；页面增强滤镜与纸张尺寸 2 个 `FilterChip` 改 `MochiChip`。
- 批处理（`BatchTaskScreen.kt`）：3 处 `NativeSurfaceCard` 改 `MochiListCard`；任务名称 `OutlinedTextField` 改 `MochiTextField`。
- 文件分析（`FileInsightsScreen.kt`）：3 处 `NativeSurfaceCard` 改 `MochiListCard`。
- 审计与文档：`audit_mochi_integration.py` 新增 R135 五页主题桥/组件 token/括号平衡/无字符串字面量跳转/无 `NativeSurfaceCard` 残留断言；`THIRD_PARTY_NOTICES.md` 追加四十九 R135 章节；报告 `reports/ROUND135_MOCHI_FILE_TOOLS_20261227.md`；经验 `experience/qf-mochi-library-integration.md` 第十三节。
- 验证：4 项静态审计 + `qf_quality_gate.py` + `qf_security_regression_check.py` 17/17 全过；未编译、未打包、未真机运行。
- 边界：未改主题定义/配色/主题切换、路由、数据层与持久化键；未新增依赖；`PdfToolboxScreen.kt`/`ImageToolboxScreen.kt` 等更大文件工具页留待后续小批。

## 六十四、全仓页面组件库化第三批：阅读中心与阅读器（Round R136）

- 背景：延续「全仓所有页面分批做」+「仅静态审计」，本轮覆盖阅读模块 5 个 UI 文件；不改主题定义/配色/切换，不编译、不打包。
- 阅读中心（`ReaderHubScreen.kt`）：公开入口包主题桥并迁 `ReaderHubScreenContent`；书源粘贴/导入地址/规则编辑/登录字段/书源重命名/章节搜索/书架搜索/分组编辑/在线搜索 9 个输入框改 `MochiTextField`（登录密码字段走 `secure = true`）；阅读热力图 30/90 天与书源管理失败/健康度筛选 4 个 `FilterChip` 改 `MochiChip`。
- 换源中心（`ReaderSourceCenterScreen.kt`）：公开入口包主题桥并迁 `ReaderSourceCenterScreenContent`；检查全部 `AssistChip` 改 `MochiChip`。
- 视觉规则编辑器（`ReaderVisualRuleEditor.kt`）：字段输入框改 `MochiTextField`（占位符承载字段标题，保留多行）。
- 阅读器（`ReaderScreen.kt`）：公开入口包主题桥并迁 `ReaderScreenContent`；正文搜索输入框改 `MochiTextField`。
- 阅读分页（`ReaderPaginatedSurface.kt`）：批注编辑与批注 JSON 导入 2 个输入框改 `MochiTextField`（多行 `maxLines` 6/9）。
- 审计与文档：`audit_mochi_integration.py` 新增 R136 五文件主题桥/组件 token/旧控件零残留/括号平衡/无字符串字面量跳转断言；`THIRD_PARTY_NOTICES.md` 追加五十 R136 章节；报告 `reports/ROUND136_MOCHI_READER_20261227.md`；经验第十二节后续补记。
- 验证：4 项静态审计 + `qf_quality_gate.py` + `qf_security_regression_check.py` 17/17 全过；未编译、未打包、未真机运行。
- 边界：未改主题定义/配色/主题切换、路由、数据层与持久化键；未新增依赖；音乐与视频模块留待后续批次。

## 六十五、全仓页面组件库化第四批：音乐五页（Round R137）

- 背景：延续「全仓所有页面分批做」+「仅静态审计」，本轮覆盖音乐个人、搜索、历史、主题面板、本地曲库五页；不改主题定义/配色/切换，不编译、不打包。
- 音乐个人页（`MusicMineScreen.kt`）：公开入口包主题桥并迁 `MusicMineScreenContent`；编辑昵称/签名与诊断日志搜索 3 个输入框改 `MochiTextField`。
- 在线搜索页（`MusicSearchScreen.kt`）：公开入口包主题桥并迁 `MusicSearchScreenContent`；搜索框改 `MochiTextField`（保留原清除图标状态复位回调与 IME 搜索动作），聚合平台与类型筛选 2 个 `FilterChip` 改 `MochiChip`。
- 最近播放页（`MusicHistoryScreen.kt`）：公开入口包主题桥并迁 `MusicHistoryScreenContent`；搜索框改 `MochiTextField`，时间范围与排序芯片改 `MochiChip`。
- 音乐主题面板（`MusicThemeSheet.kt`）：公开入口包主题桥并迁 `MusicThemeSheetContent`；自定义 HEX 输入框改 `MochiTextField`（非法 HEX 提示），动态取色与风格芯片改 `MochiChip`。
- 本地曲库（`MusicLibraryScreen.kt`）：公开入口包主题桥并迁 `MusicLibraryScreenContent`；搜索框改 `MochiTextField`，分组模式芯片改 `MochiChip`。
- 审计与文档：`audit_mochi_integration.py` 新增 R137 五页断言；`THIRD_PARTY_NOTICES.md` 追加五十一 R137 章节；报告 `reports/ROUND137_MOCHI_MUSIC_UI_20261227.md`。
- 验证：4 项静态审计 + `qf_quality_gate.py` + `qf_security_regression_check.py` 17/17 全过；未编译、未打包、未真机运行。
- 边界：未改主题定义/配色/切换、路由、数据层与持久化键；未新增依赖；其余音乐弹层与播放器页面留待后续批次。

## 六十六、全仓页面组件库化第五批：音乐弹层与导入五页（Round R138）

- 背景：延续「全仓所有页面分批做」+「仅静态审计」，本轮覆盖音效、提醒、自定义音源、口味与导入五个音乐面板；不改主题定义/配色/切换，不编译、不打包。
- 音效面板（`MusicSoundSheet.kt`）：入口包主题桥并迁 `MusicSoundSheetContent`；均衡预设、设备适配、动态模式 3 组 `FilterChip` 改 `MochiChip`。
- 收听提醒（`MusicReminderSheet.kt`）：入口包主题桥并迁 `MusicReminderSheetContent`；重复规则与提前通知 2 组 `FilterChip` 改 `MochiChip`。
- 自定义音源（`MusicLxSheet.kt`）：入口包主题桥并迁 `MusicLxSheetContent`；优选模式与日志级别筛选 2 组 `FilterChip` 改 `MochiChip`。
- 口味选择（`MusicTasteSheet.kt`）：入口包主题桥并迁 `MusicTasteSheetContent`；语言与歌手标签 2 组 `FilterChip` 改 `MochiChip`。
- 歌单导入（`MusicImportSheet.kt`）：入口包主题桥并迁 `MusicImportSheetContent`；平台筛选 2 个 `FilterChip` 改 `MochiChip`，导入输入框改 `MochiTextField`（多行 `maxLines = 3`）。
- 审计与文档：`audit_mochi_integration.py` 新增 R138 五页断言；`THIRD_PARTY_NOTICES.md` 追加五十二 R138 章节；报告 `reports/ROUND138_MOCHI_MUSIC_SHEETS_20261227.md`。
- 验证：4 项静态审计 + `qf_quality_gate.py` + `qf_security_regression_check.py` 17/17 全过；未编译、未打包、未真机运行。
- 边界：未改主题定义/配色/切换、路由、数据层与持久化键；未新增依赖；其余音乐弹层、播放器与视频/图像页留待后续批次。

## 六十七、全仓剩余页面一次性批量迁移（Round R139）

- 背景：用户允许编译校验并要求一次性改完剩余页面；本轮对全仓 129 个含旧控件文件批量迁移，旧控件直调清零。
- 批量迁移：`NativeSurfaceCard` → `MochiListCard` 117 处（其中 3 处点击卡片改为 `Modifier.clickable`）；`FilterChip`/`AssistChip` → `MochiChip` 248 处；`OutlinedTextField` → `MochiTextField` 266 处；补充基于括号解析的迁移脚本 `tools/bulk_migrate_mochi.py`。
- 手工收尾：`RadioScreen`、`NotificationCenterScreen`、`ToolManagerScreen` 点击卡片改可点击 `MochiListCard`；`MtFileBrowserUi` 搜索框、`CurrencyScreen` 下拉展示框改 `MochiTextField`；`VideoDiscoveryScreen`、`MemoScreen` 残留芯片改 `MochiChip`；恢复 `ThemeComponents.kt` 的 `NativeSurfaceCard` 包装定义避免误替换。
- 审计与文档：`audit_mochi_integration.py` 增加 R139 全仓旧控件直调扫描（仅允许 `QfButtons.kt` / `ThemeComponents.kt` 包装内部实现）；`THIRD_PARTY_NOTICES.md` 追加五十三节；报告 `reports/ROUND139_MOCHI_ALL_REMAINING_20261227.md`。
- 验证：`./gradlew :app:compileDebugKotlin --no-daemon --offline --max-workers=1 -Dorg.gradle.jvmargs="-Xmx2560m ..."` 通过（JDK 17，原因是 4GB 容器默认 1792m 首次全量编译 OOM）；4 项静态审计 + 质量门禁 + 安全回归 17/17 全过；未打包 APK、未真机运行。
- 边界：未改主题定义/配色/切换、路由、数据层与持久化键；未新增依赖；自定义包装 `QfFilterChip`/`CinemaFilterChip` 保持原实现。

## 六十八、全局组件库主题桥与 release 打包（Round R140）

- 背景：R139 批量迁移后剩余边界是部分页面未单独包主题桥；本轮在 `MainActivity` 应用内容根部统一包 `MochiMaterialTheme(useMochiControls = true)`，全仓页面与弹窗一次覆盖，不改主题定义/配色/切换/偏好键。
- 主题桥位置：`ToolboxTheme` 内层、根 `Box` 外层；已有页面级主题桥保留并自然嵌套。
- 打包：`./gradlew :app:assembleRelease --no-daemon --offline --max-workers=1 --no-parallel -x lintVitalRelease -x lintVitalAnalyzeRelease -Dorg.gradle.jvmargs="-Xmx2450m ..."` 成功（16m33s）；输出 `app-arm64-v8a-release.apk` / `app-universal-release.apk` / `app-x86_64-release.apk`。
- 审计与文档：`audit_mochi_integration.py` 增加 R140 `MainActivity` 全局主题桥断言；`THIRD_PARTY_NOTICES.md` 追加五十四节；报告 `reports/ROUND140_GLOBAL_MOCHI_BRIDGE_RELEASE_20261227.md`。
- 验证：`compileDebugKotlin`、`assembleRelease`、4 项静态审计 + 质量门禁 + 安全回归 17/17 全过；未真机运行；versionCode 26 / versionName 2.6 不变。

## 六十九、修复启动闪退 + 统一清风工具箱存储目录（Round R141）

- 背景：用户反馈 R140 release 版启动闪退，并追加要求把日志和软件下载/存储统一放到「清风工具箱」文件夹，按 `music`、`photos`、`video`、`log` 分类。
- 启动闪退修复：`ui/QfTypedRoutes.kt` 中 `QfTypedRoute.Companion` 的 `all` 与 `byRoute` 改为 `by lazy`，避免类初始化阶段急切创建全部 data object 形成 `<clinit>` 循环初始化 NPE（崩溃栈 `QfTypedRoute.<clinit>` / `MainScreen.kt:195`）。
- 统一存储布局：新增 `core/storage/AppStorage.kt`，公共根目录为 `Download/清风工具箱/`，分类为 `music`（音乐/歌词）、`photos`（二维码/放大镜/图片查看器/统计卡片/云析二维码）、`video`（单文件视频）、`log`（崩溃快照/启动报告/应用日志/音乐日志/云析日志）、`files`（云盘/清风快传/云析下载与备份）、`update`（本地更新 APK）。
- 日志：`CrashExport.kt` 改写到 `Download/清风工具箱/log`；`CrashReportDialog` 文案同步；`MusicLog.kt` 的 MediaStore 文件与查询改按 `Download/清风工具箱/log`（修复同名旧目录查询）；`QfLog.kt` 优先公共 `log` 目录，无「所有文件访问」权限则回退私有 `filesDir/logs`，读取/清理合并公共与私有目录。
- 媒体与下载：`MusicDownloader.kt` 默认目录归一为 `Download/清风工具箱/music`；`VideoDownload.kt` 从 `Movies/清风影厅` 改到 `Download/清风工具箱/video`（`DownloadManager` 与队列文案同步）；图片保存改走 `MediaStore.Downloads` 写入 `Download/清风工具箱/photos`；`CloudDriveRepository.kt` 写 `files`；`DirectStore.kt` 写 `files/清风快传` 并同步提示文案；`ChartExporter.kt`（module-chart）写 `photos`；`LocalUpdate.kt` 增加扫描 `Download/清风工具箱/update`（保留旧 `qingfeng-updates` 兼容）。
- 云析模块：`feature-yunx/StorageDirs.kt` 改为同一根目录并定义 `files/log/photos` 相对路径；`DownloadSaver.kt` 默认下载落 `Download/清风工具箱/files`；`AuthBackupManager.kt` 备份落 `files`；`LogExporter.kt` 日志落 `log`；`SupportScreen.kt` 二维码落 `photos`；`DownloadScreen.kt` 保存目录提示同步。
- 边界：不改主题定义/配色/切换、路由、数据层与持久化键；不新增依赖与权限；HLS/DASH 离线缓存仍留应用私有目录；旧目录已有文件不自动搬移；versionCode 26 / versionName 2.6 不变。
- 验证：`audit_theme_language.py`、`audit_ios_controls.py`、`audit_home_ios.py`、`audit_mochi_integration.py`、`qf_quality_gate.py`（907 文件，Errors 0 / warnings 0）、`qf_security_regression_check.py` 17/17、`test_round340_accel_local_update.py` 通过；release 打包结果见 `reports/ROUND141_STORAGE_UNIFIED_RELEASE_20261227.md`。

## 七十、全量启动与设计逻辑审计 + 单 arm64 release（Round R142）

- 背景：用户要求「全面检查设计逻辑，软件 bug，我不要打不开的软件」，并重申以后只打一个包。
- 类型路由修复：`QfTypedRoute.all` 补入遗漏的 `WidgetCenter`；移除与 `ToolHealth` / `ToolDevice` 重复的 `Health` / `Device` 对象（路由值 `tool_health` / `tool_device` 去重），同步修复 `DiagnosticScreen` 对 `QfTypedRoute.Device` 的旧引用。最终 169 个静态 `data object` 与 `all` 169 项一一对应，无重复路由。
- 偏好读取加固：新增 `core/storage/SafePrefs.kt`（`safeString` / `safeStringSet` / `safeInt` / `safeBoolean` / `safeFloat`），把 `HomeScreen`、`MainScreen`、`Navigation`、`Theme`、`ToolLayoutStore`、`WaterIntakeStore`、`MusicGlass`、`ReaderReadingStatsStore` 共 8 个启动关键文件中的裸 SharedPreferences 强类型读取改为 `runCatching` 回退默认值，避免坏 key 触发 `ClassCastException` 启动闪退。
- 外部入口白名单：`MainActivity.sanitizeRoute` 改为 `FeatureRegistry.all + FeatureRegistry.bottom + QfTypedRoute.all.map { it.route } + 兼容显式列表`，修复 `batch_tasks`、`reader_source_center`、`file_cleaner`、`file_insights`、`automation`、`life_tools` 等通知/自动化/小组件深链被静默拦截的问题。
- 审计与测试：新增 `tools/audit_r142_startup_safety.py`（类型路由/路由闭合/启动偏好安全/白名单/初始化隔离/Manifest/单包配置 7 组检查）与 `QfTypedRouteStartupTest`（JVM 真实初始化 `QfTypedRoute` 与 `all`，4/4 通过）；`check_dex_runtime_classes.py` 扩充 `MainActivity`、`QfTypedRoute`、`SafePrefsKt`、`LogGuard`、`CrashReportStore` 等必需类；`audit_mochi_integration.py` 的类型路由对象下限随去重更新为 169。
- 单包构建：`app/build.gradle.kts` 的 ABI splits 改为仅 `arm64-v8a` 且 `isUniversalApk = false`，release 目录只产出 `app-arm64-v8a-release.apk`。
- 验证：`audit_r142_startup_safety.py` 全 PASS；主题/组件/首页/组件库/质量门禁（908 文件，Errors 0 / warnings 0）/安全回归 17/17/本地更新静态核对全过；`testReleaseUnitTest` 4/4 通过；`:app:assembleRelease` 成功；`apksigner` v2 验签通过；`aapt2` 核对 `v2.6 / versionCode 26`、`native-code: arm64-v8a`；APK dex 关键类自检与 `QfTypedRoute.<clinit>` 字节码核对通过（仅 `LazyKt.lazy`，不急切触碰 data object）。产物 SHA256 `45104992a2c4b0664bb4f6376efec13b99e0b2bf08a1037275b59fc3b5f981b8`，详见 `reports/ROUND142_STARTUP_DESIGN_AUDIT_RELEASE_20261227.md`。
- 边界：未改版本号、签名、依赖、主题定义/配色、数据持久化键与页面业务逻辑；当前环境无真机/模拟器，未做真机启动实测。
