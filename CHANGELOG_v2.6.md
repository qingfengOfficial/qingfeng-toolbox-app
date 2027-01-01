# 清风工具箱 v2.6 更新公告记录

> 记录时间：2026-12-17（UTC+8）  
> 版本基线：versionName 2.6 / versionCode 26（迭代期版本号保持冻结）

## 2027-01-01 迭代记录（v79–v88）

- v79–v84：暖纸主题卡片圆角补齐；更新检测限制为每次冷启动只自动检查一次、页面切换不重复弹出，并新增“今日不再提示”，手动“软件更新”入口不受限；重做日志控制台与错误日志 UI；清风影厅按选定的 NextPlayer 移植播放控制层；全应用跳转/返回按根 Tab 访问历史与模块内子标签逐级回退；源码包历史日志与归档说明合并整理。
- v85：全屏天气地图按参考版式重做——白色顶栏仅保留返回与城市名，浅色全幅真实瓦片底图，左侧图例色标与刷新/复位按钮，右侧七图层竖栏（降水/台风/温度/气压/风场/湿度/云图），底部天气提示气泡与时间轴，保留真实数据来源与底图署名；`WeatherRealTileMap` 原瓦片地图分支与天气首页小卡片省份地图保持不变。
- v86：修复更新检测在冷启动被“当天已提示”持久化标记静默的问题；现在每次冷启动仍会检测并在有更新时提示一次，“今日不再提示”仅在用户主动选择后对当天且当前安装包生效，安装新 APK 后自动恢复检测。
- v87：① 自动更新检查改为官方 API + 全部公开加速 API 并发竞速（单条短超时、首个成功立即返回，不再被直连限流/超时拖到 10 秒以上），冷启动提示延迟降至 300ms，自动检查开始 / 跳过 / 发现新版本 / 失败写入 QfLog 便于排查；② 全屏地图新增覆盖全国（73–135°E、18–54°N）的 10×14 真实网格气象场（Open-Meteo 并行获取，失败时由城市点位反距离插值兜底并写入缓存）：气压图层用 marching squares 绘制全屏等压线与 hPa 标注（网格双线性加密 ×2），云图改为网格云量/湿度/降水驱动的程序化卫星云图纹理，风场图层改用深色底图 + 逐帧推进的发光动态风线（弱风青 / 中风黄 / 强风橙）。
- v88：① 更新检测改回纯直连 GitHub 官方 Releases API（不再走任何加速镜像，连接 10s / 读取 20s），自动更新弹窗改为随首屏直接启动、进程内仅自动检查一次，失败原因写入 QfUpdater 日志；② 等压线升级为 1 hPa 间隔密集绘制（5 hPa 主线加粗并标注，网格双线性加密 ×4，次线更细、主线对比更强）；③ 动态风线密度大幅提升：12×16 种子网格 + 每流线双风带错相流动 + 低对比静态流线底流场，分青绿/天蓝/黄/橙金四档发光风线。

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


---

# 逐轮变更归档（R64–R122，已合并）

> 原根目录 `CHANGELOG_v2.6_R64.md` 至 `CHANGELOG_v2.6_R122.md` 单轮文件已合并到本文件，按轮次倒序排列；原文件名保留为斜体索引，便于历史报告与测试追溯。

## 合并索引

- `CHANGELOG_v2.6_R122.md` → 见下方“CHANGELOG_v2.6_R122”
- `CHANGELOG_v2.6_R121.md` → 见下方“CHANGELOG_v2.6_R121”
- `CHANGELOG_v2.6_R120.md` → 见下方“CHANGELOG_v2.6_R120”
- `CHANGELOG_v2.6_R119.md` → 见下方“CHANGELOG_v2.6_R119”
- `CHANGELOG_v2.6_R118.md` → 见下方“CHANGELOG_v2.6_R118”
- `CHANGELOG_v2.6_R117.md` → 见下方“CHANGELOG_v2.6_R117”
- `CHANGELOG_v2.6_R116.md` → 见下方“CHANGELOG_v2.6_R116”
- `CHANGELOG_v2.6_R115.md` → 见下方“CHANGELOG_v2.6_R115”
- `CHANGELOG_v2.6_R114.md` → 见下方“CHANGELOG_v2.6_R114”
- `CHANGELOG_v2.6_R113.md` → 见下方“CHANGELOG_v2.6_R113”
- `CHANGELOG_v2.6_R112.md` → 见下方“CHANGELOG_v2.6_R112”
- `CHANGELOG_v2.6_R111.md` → 见下方“CHANGELOG_v2.6_R111”
- `CHANGELOG_v2.6_R110.md` → 见下方“CHANGELOG_v2.6_R110”
- `CHANGELOG_v2.6_R109.md` → 见下方“CHANGELOG_v2.6_R109”
- `CHANGELOG_v2.6_R107.md` → 见下方“CHANGELOG_v2.6_R107”
- `CHANGELOG_v2.6_R106.md` → 见下方“CHANGELOG_v2.6_R106”
- `CHANGELOG_v2.6_R105.md` → 见下方“CHANGELOG_v2.6_R105”
- `CHANGELOG_v2.6_R104.md` → 见下方“CHANGELOG_v2.6_R104”
- `CHANGELOG_v2.6_R103.md` → 见下方“CHANGELOG_v2.6_R103”
- `CHANGELOG_v2.6_R102.md` → 见下方“CHANGELOG_v2.6_R102”
- `CHANGELOG_v2.6_R101.md` → 见下方“CHANGELOG_v2.6_R101”
- `CHANGELOG_v2.6_R100.md` → 见下方“CHANGELOG_v2.6_R100”
- `CHANGELOG_v2.6_R99.md` → 见下方“CHANGELOG_v2.6_R99”
- `CHANGELOG_v2.6_R98.md` → 见下方“CHANGELOG_v2.6_R98”
- `CHANGELOG_v2.6_R97.md` → 见下方“CHANGELOG_v2.6_R97”
- `CHANGELOG_v2.6_R96.md` → 见下方“CHANGELOG_v2.6_R96”
- `CHANGELOG_v2.6_R95.md` → 见下方“CHANGELOG_v2.6_R95”
- `CHANGELOG_v2.6_R94.md` → 见下方“CHANGELOG_v2.6_R94”
- `CHANGELOG_v2.6_R93.md` → 见下方“CHANGELOG_v2.6_R93”
- `CHANGELOG_v2.6_R92.md` → 见下方“CHANGELOG_v2.6_R92”
- `CHANGELOG_v2.6_R91.md` → 见下方“CHANGELOG_v2.6_R91”
- `CHANGELOG_v2.6_R90.md` → 见下方“CHANGELOG_v2.6_R90”
- `CHANGELOG_v2.6_R89.md` → 见下方“CHANGELOG_v2.6_R89”
- `CHANGELOG_v2.6_R88.md` → 见下方“CHANGELOG_v2.6_R88”
- `CHANGELOG_v2.6_R87.md` → 见下方“CHANGELOG_v2.6_R87”
- `CHANGELOG_v2.6_R86.md` → 见下方“CHANGELOG_v2.6_R86”
- `CHANGELOG_v2.6_R85.md` → 见下方“CHANGELOG_v2.6_R85”
- `CHANGELOG_v2.6_R84.md` → 见下方“CHANGELOG_v2.6_R84”
- `CHANGELOG_v2.6_R83.md` → 见下方“CHANGELOG_v2.6_R83”
- `CHANGELOG_v2.6_R82.md` → 见下方“CHANGELOG_v2.6_R82”
- `CHANGELOG_v2.6_R81.md` → 见下方“CHANGELOG_v2.6_R81”
- `CHANGELOG_v2.6_R80.md` → 见下方“CHANGELOG_v2.6_R80”
- `CHANGELOG_v2.6_R79.md` → 见下方“CHANGELOG_v2.6_R79”
- `CHANGELOG_v2.6_R78.md` → 见下方“CHANGELOG_v2.6_R78”
- `CHANGELOG_v2.6_R77.md` → 见下方“CHANGELOG_v2.6_R77”
- `CHANGELOG_v2.6_R76.md` → 见下方“CHANGELOG_v2.6_R76”
- `CHANGELOG_v2.6_R75.md` → 见下方“CHANGELOG_v2.6_R75”
- `CHANGELOG_v2.6_R74.md` → 见下方“CHANGELOG_v2.6_R74”
- `CHANGELOG_v2.6_R73.md` → 见下方“CHANGELOG_v2.6_R73”
- `CHANGELOG_v2.6_R72.md` → 见下方“CHANGELOG_v2.6_R72”
- `CHANGELOG_v2.6_R71.md` → 见下方“CHANGELOG_v2.6_R71”
- `CHANGELOG_v2.6_R70.md` → 见下方“CHANGELOG_v2.6_R70”
- `CHANGELOG_v2.6_R69.md` → 见下方“CHANGELOG_v2.6_R69”
- `CHANGELOG_v2.6_R68.md` → 见下方“CHANGELOG_v2.6_R68”
- `CHANGELOG_v2.6_R67.md` → 见下方“CHANGELOG_v2.6_R67”
- `CHANGELOG_v2.6_R66.md` → 见下方“CHANGELOG_v2.6_R66”
- `CHANGELOG_v2.6_R65.md` → 见下方“CHANGELOG_v2.6_R65”
- `CHANGELOG_v2.6_R64.md` → 见下方“CHANGELOG_v2.6_R64”

<!-- CHANGELOG_START:CHANGELOG_v2.6_R122.md -->

## CHANGELOG_v2.6_R122

# CHANGELOG v2.6 · R122 · 内容哈希记忆化（LruCache 按脚本文本为键）

> 版本号仍为 **2.6 / versionCode 26**，工具中心仍 **125 项**，未新增依赖 / 权限 / Service。
> 按约束**未运行 Gradle 编译与打包、未真机**；以下为源码 + 静态核对。

## 一句话

R120 让 `stateOf` 每次都算内容哈希，而 `stateOf` 与 `statusLabel` 会在列表每次重组时对同一条脚本各算一遍
（一条 74–127KB）——十几条源时每次重绘就是几 MB 的 SHA-256。本轮把它**缓存起来**：同一段脚本文本只算一次。
**判定逻辑一行没改**，只省重复计算。

## 1. 改了什么（`media/MusicCloudSources.kt`）

```kotlin
import android.util.LruCache

private const val CONTENT_SHA_MEMO_ENTRIES = 16
private val contentShaMemo = LruCache<String, String>(CONTENT_SHA_MEMO_ENTRIES)

fun contentSha(installed: LxJsSource): String? {
    val content = installed.content
    if (content.isBlank()) return null          // fileUri 模式无文本缓存 → 退回版本号比较
    contentShaMemo.get(content)?.let { return it }
    val sha = sha256Hex(content)
    contentShaMemo.put(content, sha)
    return sha
}
```

调用方一行没动：`stateOf` 的 `val localSha = contentSha(installed)`、`contentVerified`、
面板的 `MusicCloudSources.contentSha(it)?.take(8)`、`install()` 的短路比对，全部自动受益。

## 2. 键为什么用「脚本文本」，不用 `(id, length)`

上一轮（R120 之后）的设想是 `(id, length) → sha` 的 LruCache。**本轮否掉了这个键**：

- 作者**原地改一两个字、长度不变**时，`(id, length)` 会命中旧哈希 → `stateOf` 判「已一致」→
  正好把 R120 要发现的那类「同版本号被换内容」吃掉；
- 用内容本身做键：内容变了键就变了，**不可能命中旧值**；
- 成本可接受：Kotlin/JVM 的 `String` 不可变，`equals` 同实例先比引用（O(1)），`hashCode` 首次算出后缓存在 String 对象里，
  所以命中是一次哈希表查找；键存的就是原字符串引用，**不复制脚本文本**；
- 容量 16 条：脚本对象本来就在 `lxSources` 内存里，被挤出去的重新算一次即可；最坏多占 ~16 × 127KB ≈ 2MB（且与原对象共享）。

反过来，`sha256Hex` 本身**不做缓存**：清单文本、下载文本只算一两次，缓存它们只白占内存，还可能记错。

## 3. 测试

`tools/test_round352_content_hash_memo.py`：

1. 结构断言：`LruCache` 导入、容量常量 16、`contentShaMemo` 实例、`get → sha256Hex → put` 的顺序、空内容判空；
2. **反弱键断言**：缓存读写实参必须是 `content`，不得出现 `installed.id`、`.length` 之类键；不得暴露 `remove/evictAll` 手工失效入口；
3. `sha256Hex` 内不得出现缓存；
4. **行为复刻（Python 真跑一份等价 LRU）**：同内容第二次命中不重算；**等长不同内容得到不同哈希**；
   空内容返回 null 且不计数；容量 16 塞满后再插第 17 条时最旧一条被挤掉（重建）、未被淘汰的仍命中；
5. `check_common` 17 参口径（公告 / OpenSource / README / CHANGELOG / 报告 / 经验）。

**历史断言**：`test_round350`（R120）此前写死 `installed.content.takeIf { it.isNotBlank() }?.let { sha256Hex(it) }`，
本轮 `contentSha` 改写后该断言过时 → 按新结构改为「取 content → 空内容判空 → 先查缓存再算」三条，非删断言。

## 4. 验证

- `python3 tools/test_round352_content_hash_memo.py` → PASS
- R109–R121 回归全 PASS（`test_round339`…`test_round351`）
- **顺带清掉 8 个历史噪声测试**（R87–R94：`test_round317`…`test_round324`）——它们把 README 版本头正则写死到 R99、把 `loop-state.task_id` 写死成 `task-20261225-r9x`，轮次进到 R122 后必挂。只放宽了正则（加 `1\d{2,}` 分支、`task-\d{8}-r\d{2,}` 分支）并同步它们的互查元断言，**断言语义没放宽**；`tools/test_round3*.py` 38 个现在 **全 PASS**。
- `lh validate`：177 节点 / 293 边；门禁 `can_stop=YES`；`校验索引.py` 通过

## 5. 未做 / 边界

- **未编译、未真机**：「掉帧是否真的没了」只能靠真机看，本轮只保证不再重复计算。
- 16 条容量是拍的经验值：清单超过 16 条且同时装载 16 个以上已获取源时，最旧的会被挤掉重算（每条仍只算一次，只是可能多算）。
  若以后源数到几十条，可改成按字节计（`sizeOf` 覆盖率）——本轮没做，因为需要真机先确认有压力。
- 无并发压测：`LruCache` 自身线程安全；`contentSha` 若在多个线程同时首次遇到同一内容，可能各算一次、put 两次（结果相同，无害）。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R122.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R121.md -->

## CHANGELOG_v2.6_R121

# CHANGELOG v2.6 · R121 · 云端音源列表按日期列出、用户自己勾选

> 版本号仍为 **2.6 / versionCode 26**，工具中心仍 **125 项**，未新增依赖 / 权限 / Service。
> 按约束**未运行 Gradle 编译与打包、未真机点按**；以下为源码 + 静态核对 + 可复现的网络实测。

## 一句话

进音乐页的音源提醒改成「把云端清单整份列出来、按收录日期倒序、勾几个装几个」，
顺带修掉两处会让这套列表看起来「不可用」的真实缺陷：**弹窗读的是代码内置清单**、
**含中文的脚本地址没做百分号编码（GitHub raw 直接 400）**。

## 1. 列表按收录日期倒序（`MusicCloudSources.kt`）

| 项 | 做法 | 为什么这么做 |
| --- | --- | --- |
| 新字段 `added` | `YYYY-MM-DD`，清单手工维护，`parseCatalog` 读取 | 只做排序与展示，**不参与**「要不要更新」的判定（那是 R120 内容哈希的事） |
| 新字段 `risk` | 自由文本，如「混淆加密不可审计」「许可未声明」 | 自选的前提是看得见代价，不能只把好处摆在勾选框旁边 |
| `sortedByDate()` | `sortedWith(compareByDescending { normalizeDate(added) })` | `YYYY-MM-DD` 定长，字典序等于时间序，不用解析日期；`sortedWith` 是**稳定排序**，同一天的多条保持清单原顺序 |
| `normalizeDate()` | 只认 10 位且第 5、8 位是 `-`、其余全是数字 | `2026/12/26`、`12-26`、`近期` 一律判「未标」，不给它们编造位置 |
| 未标日期 | 空串参与降序比较 → 自然沉到末尾，UI 显式写「未标日期」 | 不拿今天顶上，也不按版本号假装顺序 |
| `dateLabel()` / `latestDate()` | `12-26 收录` / 列表头「最近收录 2026-12-26」 | 面板与弹窗共用同一套文案，避免两处各写一份 |

## 2. 进音乐页提醒：从「一键推荐」改成「云端清单 + 多选」（`MusicSourcePrompt.kt`）

改之前（R109 起）：

- 列的是 `MusicCloudSources.FALLBACK.filter { it.recommended }`——**代码内置**清单，往仓库加源对这个弹窗无效；
- 按钮是「一键获取推荐」，装哪几个由代码替你决定。

改之后：

- `LaunchedEffect` 里**真读** `MusicCloudSources.loadCatalog(context)`，读不到才回退兜底并在弹窗里写明「云端清单没取到」；
- 全部条目按 `sortedByDate` 排列，每条一个 `Checkbox`，行内显示 `名称 v版本 · 12-26 收录` 与 `平台 · 许可`，`risk` 非空时红字单列一行；
- 默认只勾 `recommended` 的条目（给个起点），用户改动后完全按用户的勾选走；
- 按钮文案随状态变化：`读取中…` → `请勾选` → `获取选中 N 个` → `获取中…`；
- 列表区 `heightIn(max = 300.dp)` + `verticalScroll`：条目会越加越多，不设上限会把按钮挤出屏幕；
- 勾选状态按 `source.id` 存 `Set<String>`，**不按下标**——清单刷新后顺序会变，按下标存会错位到别的源上；
- 串行安装：并发下载同一个 GitHub 前缀会互相抢探活缓存，串行还能让第一条先可用。

## 3. 面板同步（`MusicEcosystemSheet.kt`）

- `applyCatalog` 里统一 `sortedByDate(catalog.sources)`，面板、`更新全部`、自检遍历共用同一份日期序，避免三处各排一次还排得不一样；
- 卡片 meta 追加 `dateLabel()`；新增 `risk` 参数并在状态行上方红字渲染（获取之前就该看到）。

## 4. 清单（`deploy/music-sources.json`）

三条补 `"added": "2026-12-26"`（R108/R111 实际收录日），`note` 里补上新字段说明。文件 2436 B → **2698 B**，仍需重新签名后才能被 App 采用（R115 fail closed）。

## 5. 顺带修掉的真 bug：含中文路径的 URL 没编码 → GitHub raw 400

**现象**：清单里墨澜两条的路径是 `墨澜音乐源v2.4.0.js`（中文未编码）。`java.net.URL` 不会替调用方编码，
`HttpURLConnection` 把字符按平台编码直接写进请求行，GitHub raw 收到原始 UTF-8 字节就回 **400**。
用户在 App 里只会看到「服务器返回 400（请求失败）」，最容易被误判成**源失效**。

**复现**（本机 2026-12-27）：

```
# 1) curl 未编码
curl -s -o /dev/null -w "%{http_code}\n" \
  "https://raw.githubusercontent.com/baiji6/molanyinyueyuan/main/墨澜音乐源v2.4.0.js"
# → 400

# 2) 原始 socket 复刻 HttpURLConnection（请求行里直接写 UTF-8 路径）
python3 - <<'PY'
import socket, ssl
host="raw.githubusercontent.com"
raw_path="/baiji6/molanyinyueyuan/main/墨澜音乐源v2.4.0.js"
req=("GET "+raw_path+" HTTP/1.1\r\nHost: "+host+
     "\r\nUser-Agent: Dalvik/2.1.0\r\nAccept: text/javascript, */*\r\nConnection: close\r\n\r\n").encode("utf-8")
ctx=ssl.create_default_context()
with socket.create_connection((host,443),timeout=20) as s:
    with ctx.wrap_socket(s,server_hostname=host) as ss:
        ss.sendall(req); print(ss.recv(200).split(b"\r\n")[0].decode("latin1"))
PY
# → HTTP/1.1 400 Bad Request

# 3) 百分号编码后
# → 200 / 126,684 B（raw 与 jsDelivr 均一致）
```

**修法**（`MusicSourceStore.encodeUrlForRequest` / `encodeUrlPart`）：

1. 纯 ASCII 的 URL 原样返回——绝大多数地址不走这段，零风险零开销；
2. 已存在的 `%XX` 原样保留，**不二次编码**成 `%25XX`（否则 jsDelivr 的 `@main`、已编码的中文路径全废）；
3. 只编码 `path` / `query` / `fragment`，`scheme://authority` 段原样（主机名不会有中文）；
4. 按**码点**编码，代理对被拆成两个半字符时不会写出乱码字节。

## 6. 未做 / 边界

- **未编译、未真机**：勾选框点击、300dp 列表滚动、`Checkbox` 在 360dp 下与名称换行的关系，全部待真机验收。
- **日期排序暂时看不出差异**：清单仅 3 条且同日收录（2026-12-26 是它们真实进清单的日子）。日期字段的价值在以后加源自动置顶、以及让用户看见某条多久没更新，不是这一轮就能「看得见的效果」。
- **墨澜 2.4.1 加不进清单**：上游仓库实测 404（raw 与 jsDelivr 都 404），用户本地那份 `墨澜音乐源v2.4.1.js` 属未发布版本，不列入云端清单。
- **未扩容清单**：用户此前上传的栖弦 / 宇宙 / 洛雪等 ZIP 仍缺公网可分发的稳定地址与许可声明，镜像到本仓库涉及再分发，需用户明确表态后再做。
- `sha256Hex(content)` 仍无记忆化（R120 遗留）：十几条源时每张卡片每次重组都算一遍 74–127KB 的哈希，可能掉帧。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R121.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R120.md -->

## CHANGELOG_v2.6_R120

# R120：音源更新按内容哈希判定（不再只看版本号）

> 版本号仍 **2.6 / versionCode 26**，工具中心仍 125 项，无新增依赖 / 权限 / Service / 资产。

## 一、问题：版本号是作者随手写的字符串，内容才是事实

原判定（R109–R119）：

```kotlin
compareVersion(installed.version, cloud.version) < 0 -> OUTDATED
compareVersion > 0 -> LOCAL_NEWER
else -> INSTALLED            // 版本号相同 → 判定「已一致」
```

三个现实情况让「版本号相同 = 内容相同」不成立：

1. **作者原地改脚本不升版本号**——修 bug、换接口、改加密，版本号还是 `4.0.2`；
2. **版本号写在脚本头里**（`@version`），清单里的 `version` 是手工抄的，两边经常不一致；
3. **同一版本号多渠道分发**——raw 分支被强推、jsDelivr 缓存旧、作者回滚。

结果是：用户永远看到「已获取 v4.0.2（与清单一致）」，实际内容是三天前的。

## 二、改法：内容哈希优先，版本号降级为「区分语义」

```kotlin
fun stateOf(sources, cloud): MusicCloudState {
    val installed = installedOf(...) ?: return NOT_INSTALLED
    val cloudSha = cloud.sha256  // 清单声明
    val localSha = contentSha(installed)  // 本机脚本实际内容的 SHA-256
    if (cloudSha != null && localSha != null) {
        if (localSha == cloudSha) return INSTALLED              // 内容一致才算已一致
        return if (compareVersion(installed.version, cloud.version) < 0)
            OUTDATED                                            // 有新版
        else
            CONTENT_CHANGED                                     // 同版本内容被换
    }
    // 清单没哈希 / fileUri 无文本缓存 → 退回版本号比较
    ...
}
```

- **`CONTENT_CHANGED` 是新状态**：文案「v4.0.2 版本号没变，但内容已不同（本机 3f2a1b9c），点击按内容更新」，
  按钮「按内容更新」，状态色同 `LOCAL_NEWER`（tertiary，提醒「看起来一样其实不一样」）；
- **`needsUpdate(state)`** 把 `OUTDATED` + `CONTENT_CHANGED` 统一成「需要更新」，
  「更新全部」的计数、卡片按钮、状态色全部走这一个判定，避免两处口径漂移；
- **`contentVerified(installed, cloud)`** 供 UI 说明「是不是内容级核对」；
  清单没写 `sha256` 时卡片显示「未声明校验值（只能比版本号）」，不假装核对过。

### 顺带的省流量：内容一致就不下载

```kotlin
if (cloudSha != null && localSha != null && cloudSha == localSha) return Result.success(installed)
return download(context, cloud)
```

「重新获取」是高频误点，以前每次都会完整下一次；现在内容一致直接返回。

## 三、保留与放弃

| 项 | 处置 |
| --- | --- |
| 本机版本高于清单 → 阻止降级 | **保留**（R114 的 `LOCAL_NEWER`）。哈希不同但清单版本更低时仍拒绝，要旧版走「回滚到兜底」 |
| 下载后按清单 `sha256` 校验 | **保留**（R111）。本轮改的是「是否需要更新」的判定，不是「下载内容是否可信」 |
| 清单签名（R115） | 不动。签的是清单，清单里的 `sha256` 因此可信 |
| 版本号 | 仍显示，用来区分「有新版」和「同版本被换内容」 |

## 四、验证（无编译条件下）

- 静态测试 `tools/test_round350_content_hash.py`：
  - `stateOf` 里哈希比较在版本号比较**之前**；
  - `CONTENT_CHANGED` 分支只在「哈希不同 且 版本不更低」时出现；
  - `needsUpdate` 覆盖两态；`install` 的短路在 `download` 之前；
  - UI 三处口径（批量筛选、按钮文案、状态色）都走 `needsUpdate` / 新状态；
  - 清单无哈希时的退回路径仍存在；
- **Python 复刻判定表**跑六种组合（见下表）；
- R109–R119 十一轮回归全 PASS。

| 本机哈希 | 清单哈希 | 版本关系 | 期望状态 |
| --- | --- | --- | --- |
| A | A | 相同 | INSTALLED |
| A | A | 本机更高 | INSTALLED（内容一致，不判降级） |
| A | B | 清单更高 | OUTDATED |
| A | B | 相同 | CONTENT_CHANGED |
| A | B | 本机更高 | LOCAL_NEWER（保持防降级） |
| 算不出 | B | 相同 | INSTALLED（退回版本号，卡片标注只比版本） |

## 五、边界与风险

1. **未编译、未真机**：`stateOf` 在每张卡片都会调一次 `sha256Hex(content)`——脚本 74–127KB，
   列表 3 条时开销可接受，但若用户导入十几个源，每次重组都全量哈希会卡。真机需实测滚动帧率；
   若掉帧，下一步加「按 (id, content.length, sha) 记忆化」。
2. **`fileUri` 模式仍只能比版本号**：脚本内容每次从文件读，没有缓存文本，算不出哈希（本轮不做读文件哈希，避免每帧 IO）。
3. **清单没写 `sha256` 就不算内容级核对**：这不是「假装安全」，UI 明确写着。
4. **`CONTENT_CHANGED` 不触发防降级**：同版本双向改动都会提示更新，用户可能被「改回旧内容」误导——
   这是「作者不升版本号」的代价，靠清单签名（谁改的清单）与用户判断兜底。
5. 未新增依赖 / 权限 / Service / 资产；版本仍 2.6 / 26；工具中心 125 项；未运行 Gradle。

## 六、下一轮接口

- **哈希记忆化**：`contentSha` 加 `LruCache(id + length → sha)`；
- **fileUri 源的内容哈希**：读取时顺手算一次并缓存（需处理 SAF 权限失效）；
- **清单侧治理**：`deploy/sign_catalog.sh` 已能在发布时校验「清单 sha256 = 线上脚本实际 sha256」，可加进发布前检查。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R120.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R119.md -->

## CHANGELOG_v2.6_R119

# R119：首选失效后一键重学（单平台、面板触发）

> 版本号仍 **2.6 / versionCode 26**，工具中心仍 125 项，无新增依赖 / 权限 / Service / 资产。

## 一、动机：撤销解决了「别用坏源」，没解决「谁才好」

R118 让首选源在连续失败后自动撤销，回到到达顺序。逻辑上正确，但对用户是**信息净损失**：

```
重学前：QQ 首选 星澜（学于 4 天前）→ 失效撤销 → QQ 无偏好
```

原本至少知道「墨澜比星澜快」，撤销后连这条也没了，等于退回 R117 之前。
要补回来只有一条路：重跑测量。但**谁来触发、跑多大**是关键。

## 二、三个刻意的设计

### 1. 播放侧绝不发请求

撤销发生在 `recordProbeFailure`——播放失败的热路径上。若在那里直接跑一次「搜索 + 取链」：

- 当前这首歌正在回退，多出来的请求会挤占 8s 探测预算；
- 失败时通常是网络最差的时刻（429、DNS 抖动），重学结果必然失真；
- R116 已明确「矩阵代价 ≈ 源数 × 5，所以要单独入口」——热路径更不该偷偷跑。

所以播放侧**只写标记**：`relearn_<平台> = 时间戳`。

### 2. 重学只测一个平台

`runMatrix` 新增 `platforms` 参数（默认 `PLATFORM_LABELS`，原行为不变），进度分母改为
`sources.size * platforms.size`，循环改用传入平台：

| 场景 | 请求量 |
| --- | --- |
| 平台矩阵（全量） | 源数 × 5 |
| 重学一个平台 | 源数 × 1 |

修一个平台的结论，不必付整张矩阵的代价。

### 3. 结论要被新数据取代，而不是叠着

- `record()` 写入某平台新结论时，一并删 `relearn_<平台>` 与 `expired_<平台>`；
- `clearRelearn()` 单独清（防御 `picks` 为空、该平台本次没来得及写）；
- 否则会出现「面板还挂着红字『首选已失效』，但偏好其实已经是新的」——自相矛盾。

## 三、实现清单

| 层 | 文件 | 变更 |
| --- | --- | --- |
| 自检 | `MusicSourceSelfCheck.kt` | `runMatrix(..., platforms = PLATFORM_LABELS)`；`total = sources.size * platforms.size`；循环改 `platforms` |
| 偏好 | `MusicSourcePreference.kt` | `KEY_RELEARN_PREFIX`；撤销时写 `relearn_`；`pendingRelearn` / `clearRelearn`；`record` 清 `relearn_`+`expired_`；`clear` 连带清 |
| 面板 | `MusicEcosystemSheet.kt` | `relearnTargets` / `relearning` 状态；「待重学：QQ · 酷狗（只测该平台，不动其它结论）」+「重学 QQ」；跑完刷新 `prefLine`、`relearnTargets`、写日志 |

面板交互顺序：失效红字 → 待重学行 → 按钮。一次只测列表第一个平台，跑完可再点下一个（不并发，避免请求叠加）。

## 四、验证（无编译条件下）

- 静态测试 `tools/test_round349_pick_relearn.py`：
  - `runMatrix` 的 `platforms` 默认值与分母计算；
  - `pendingRelearn`/`clearRelearn`/`record` 清理三处键操作；
  - **播放侧零重学**（`MusicSourceScheduler`/`MusicPlaybackResolver` 内不出现 `runMatrix` 调用）；
  - 面板状态与按钮接线；
- R109–R118 十轮回归全 PASS。

## 五、边界与风险

1. **未编译、未真机**：`runMatrix` 多一个默认参数，调用点全部兼容（默认值），但真机需确认重学按钮在
   「矩阵运行中 / 全部自检中」确实被禁用（`enabled` 条件已串上）。
2. **一次只重学一个平台**，多平台失效要点多次；这是为「请求量可控」付的代价。
3. **重学用同一关键词**（`KEYWORD = "晴天"`）：单曲测量仍是快照，只是更新了一点。
4. **不自动**：用户不点就一直是「按到达顺序」——这是有意的，避免应用在后台自行发网络请求。
5. 未新增依赖 / 权限 / Service / 资产；版本仍 2.6 / 26；工具中心 125 项；未运行 Gradle。

## 六、下一轮接口

- **批量重学**：`pendingRelearn` 已返回列表，加一个「全部重学」串行循环即可（代价 = 平台数 × 源数）；
- **后台延迟重学**：撤销时写标记 + `WorkManager` 在充电/空闲时跑，用户无感（需新增依赖，得先确认）；
- **按失败率而非次数**：`miss_` 目前只存连续次数。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R119.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R118.md -->

## CHANGELOG_v2.6_R118

# R118：首选源自愈（过期 + 连续失败撤销）

> 版本号仍 **2.6 / versionCode 26**，工具中心仍 125 项，无新增依赖 / 权限 / Service / 资产。

## 一、动机：R117 的结论是「一次性快照」

R117 把「平台矩阵测出的同平台最快源」存成偏好并接进调度。但这条结论有两个默认假设，两个都不成立：

1. **假设结论永远有效**——上游脚本会改（星澜 4.0.2 → 4.1）、线路会劣化（加速源 429）；
2. **假设只学一次就够**——用户不会每天去点「平台矩阵」，面板上也不会提醒他结论已旧。

结果就是：某平台的首选脚本坏了，之后**每一首歌**都会先试这个坏源，白烧一轮 8s 探测预算，
而用户完全不知道为什么变慢了。

## 二、两条自愈路径

### 1. 过期：满 7 天当作没学

```kotlin
private const val MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000

fun best(context, platformLabel): String? = rawBest(...).takeIf { !isStale(context) }
fun rawBest(...)  // 不看时效：面板要区分「没学过」和「学过但过期了」
fun isStale(...)  // learned_at > 7 天
```

`rankOf` 走 `best()`，所以超期后排序自动回到到达顺序，不需要用户操作。
`summary()` 改用 `rawBest()` 并追加「（已过期）」，否则面板会静默消失，用户以为从没学过。

### 2. 连续失败：2 次撤销该平台偏好

```kotlin
const val FAILURE_THRESHOLD = 2

fun noteFailure(context, sourceLabel, reason): Boolean   // 返回「本次刚撤销」
fun noteSuccess(context, sourceLabel)                    // 一次成功即清零
fun expiredNotes(context): List<String>                  // 撤销原因，供面板红字
```

四个刻意的限定：

- **只给「该平台首选」记账**。否则每个脚本都要记一本账，存储与语义都失控（`if (current != script) return false`）；
- **一次成功即清零**。只有「连续」失败才作数，偶发抽风不误杀；
- **撤销 ≠ 剔除**。只删偏好键，候选一个不删——坏源仍会被试到，只是不再排最前（调度层本就不负责过滤）；
- **与平台健康度解耦**。`MusicSourceHealthManager` 仍按平台记熔断冷却；脚本级撤销只影响同平台次序。

### 3. 接在调度器上（两行）

```kotlin
fun recordProbeSuccess(...) { ...; MusicSourcePreference.noteSuccess(context, source) }
fun recordProbeFailure(...) {
    ...; val prefRevoked = MusicSourcePreference.noteFailure(context, source, reason)
    if (prefRevoked) MusicLog.trace(traceId, "scheduler.preference", "revoked", ...)
}
```

调用点传的是候选的复合 source（`"QQ · 星澜聚合音源 · JS"`），`scriptNameOf` 能切出脚本名；
`LxRuntime` 里传的是纯 `sourceId`，切不出脚本名 → 直接跳过，不误记。

### 4. 面板：撤销要可解释

```
首选已失效 · QQ → 星澜聚合音源（连续 2 次失败 · lx_music_url_empty）· 跑一次平台矩阵可重新学习
```

红字，且在「首选源：…」常驻行下方。用户至少知道「为什么又不按首选走了」。

## 三、验证（无编译条件下）

- 静态测试 `tools/test_round348_preference_selfheal.py`：过期判定、阈值、只记首选、成功清零、
  撤销不删候选、trace 存在、面板红字、文档口径；
- **Python 复刻状态机**跑三条用例：非首选失败不记账 / 首选连续两次失败被撤销 / 中间成功一次则不清算；
- R109–R117 九轮回归全 PASS。

## 四、边界与风险

1. **未编译、未真机**：`recordProbeFailure` 在探测热路径上多一次 `SharedPreferences` 读+写（`apply()` 异步）。
   真机需确认：失败密集时不掉帧、`scheduler.preference/revoked` 只在真撤销时出现。
2. **面板提示不实时**：`expiredNotes` 在 composable 求值，播放中撤销要**下次打开面板**才可见。
   想要实时可加一个 `mutableStateOf` + 监听（本轮未做）。
3. **7 天是拍的**：没有数据支撑这个具体数值，取「一周」是因为它既比一次会话长得多、又不至于让上游大改后还留着旧结论。
4. **撤销后不会自动重学**：只回到到达顺序。要重学仍需手动跑矩阵（下一步可接「撤销后自动跑单平台矩阵」）。
5. 未新增依赖 / 权限 / Service / 资产；版本仍 2.6 / 26；工具中心 125 项；未运行 Gradle。

## 五、下一轮接口

- **撤销后自动重学**：`noteFailure` 返回 true 处已有 trace 与平台名，接 `MusicSourceSelfCheck.probePlatform` 单格即可；
- **实时失效提示**：把 `expiredNotes` 提成 `remember { mutableStateOf(...) }` + 播放侧回调；
- **按失败率而非次数**：`miss_` 目前只存连续次数，要存「尝试/失败」两个计数才能算比率。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R118.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R117.md -->

## CHANGELOG_v2.6_R117

# R117：每平台首选源（矩阵结论喂给播放调度）

> 版本号仍 **2.6 / versionCode 26**，工具中心仍 125 项，无新增依赖 / 权限 / Service / 资产。

## 一、动机：同平台的几个脚本，在调度里是「同一个人」

R116 的矩阵能告出「QQ 上星澜 5.3s、墨澜 1.2s」。但播放侧并不看这个结论——

`MusicPlaybackResolver` 把 JS 候选交给 `MusicSourceScheduler.plan` 时，候选的 source 是复合串：

```
"QQ · 星澜聚合音源 · JS"
```

`platformLabel()` 会把它解析成 `"QQ"`，于是**平台健康度、熔断冷却、得分全部按平台算**。
同一平台的两个脚本拿到完全相同的 `score`/`coolingDown`，排序链最后只剩一位：

```kotlin
.thenBy { it.index }   // 到达顺序
```

结果就是「谁先回谁赢」。矩阵刚测出墨澜比星澜快 4 倍，播放时一点用没有。

## 二、实现

### 1. 先把「取链耗时」单独量出来

`SelfCheckOutcome` 新增 `resolveMs`（默认 0，既有构造调用不受影响）：

- `elapsedMs` 是整次探测（含搜索）；
- `resolveMs` 只算 `musicUrl` 那一段。

用整次耗时排序会被「搜索快慢」污染——搜索走的是原生接口，跟脚本好坏无关。

### 2. 逐平台取首选

```kotlin
fun picks(outcomes): List<PlatformPick>
```

- 只看「声明了该平台且取链成功」的行；
- 按 `resolveMs` 升序（为 0 时退回 `elapsedMs`），同分保持原顺序（`minWithOrNull` + 稳定比较器）；
- 输出既含首选，也含 `1/1 可用` 这样的分数，便于判断「首选是否独苗」。

### 3. 存成偏好：只存第一名

`media/MusicSourcePreference.kt`（新文件）：

| 成员 | 作用 |
| --- | --- |
| `record(context, picks)` | 写 `pref_<平台> = 脚本名`；该平台「无可用源」时**移除旧键** |
| `best(context, 平台)` | 读首选脚本名 |
| `rankOf(context, sourceLabel, scriptName)` | 排序键：0 = 首选，1 = 其它（原生候选恒 1） |
| `scriptNameOf(source)` | `"QQ · 星澜聚合音源 · JS"` → `"星澜聚合音源"`；原生候选返回 null |
| `summary(context)` | 面板一行：「首选源：QQ 墨澜 · …」 |
| `clear(context)` | 清空，回到到达顺序 |

只存第一名、不存完整排序：矩阵只跑了一首样例曲，「第一名」比「第三名」可信得多，存全序会把噪声当结论。

### 4. 接到调度排序链上（唯一改播放路径的地方）

```kotlin
val scriptRank = MusicSourcePreference.rankOf(context, rawSource, MusicSourcePreference.scriptNameOf(rawSource))
...
.sortedWith(
    compareByDescending { it.decision.preferred }
        .thenByDescending { it.decision.remembered }
        .thenBy { it.decision.coolingDown }
        .thenBy { it.decision.score }        // 平台健康度
        .thenBy { it.decision.scriptRank }   // ← R117 新增
        .thenBy { it.index }                 // 原到达顺序
)
```

两个刻意的位置选择：

1. **排在健康度与冷却之后**：首选脚本正在熔断冷却时，不能被硬拉到最前白烧一轮探测；
2. **只在同平台内生效**：跨平台候选的 `score` 不同，前面那位已经分出胜负，`scriptRank` 不会把「QQ 的首选」压到「酷狗的健康源」前面。

`trace` 里追加 `/脚本名(pref)`，事后能核对「这次为什么先试它」。

### 5. 面板

- 矩阵跑完自动 `picks` → `record` → 刷新摘要；
- 结果区每平台一行「首选 · QQ → 墨澜聚合音源（1.2s，2/2 可用）」；
- 面板常驻一行「首选源：… · 播放时同平台内优先用它取链」（不展开矩阵也看得到）；
- 「清空首选」→ `clear` + 提示「播放时回到同平台按到达顺序」。

## 三、验证（无编译条件下）

- 静态测试 `tools/test_round347_platform_pick.py`：接口、排序键位置（必须 `score` 之后、`index` 之前）、
  `scriptNameOf` 不把平台名当脚本名、`record` 清理无可用源、面板接线；
- **用 Python 复刻 `picks` 与排序逻辑**跑样例：星澜 QQ 5320ms / 墨澜 QQ 1180ms →
  选 **墨澜**（证明按取链耗时而非到达顺序）；酷狗、网易云无成功 → 「无可用源」；
- 回归 R109–R116 全 PASS。

## 四、边界与风险

1. **未编译、未真机**：这是本轮唯一改到播放热路径的地方（排序链多一位）。真机要看两件事：
   `scheduler.plan` 的 trace 里 `order=` 是否出现 `(pref)`、以及首选脚本不可用时是否仍能正常回退到其它脚本。
2. **结论时效性**：来自一次矩阵（样例曲「晴天」），是「此刻这台机器上的相对快慢」，
   不是长期质量评分；上游恢复/劣化后需要重跑矩阵。当前**没有自动过期**，只在「该平台无可用源」时清键。
3. **只改次序，不改预算**：并发上限（`MusicNetworkPolicy.maxRaceCandidates`）、候选竞速数、
   8s 单源超时、220ms 收集窗口全部不动——所以即使偏好指向坏的源，也只是「先试它」，不会卡住整层。
4. **不覆盖的情况**：原生/跨源候选不参与偏好（切不出脚本名）；非 LX 链路完全不受影响。
5. 未新增依赖 / 权限 / Service / 资产；版本仍 2.6 / 26；工具中心 125 项；未运行 Gradle 编译与打包。

## 五、下一轮接口

- 想让偏好自动过期：`learned_at` 已存，加一句「超过 N 天视为无效」即可；
- 想存全序而不是首选：把 `pref_<平台>` 从「脚本名」改成「脚本名→名次」分隔串，`rankOf` 返回名次；
- 想做「播放失败时自动重跑该平台矩阵」：`probePlatform` 已是单格函数，失败计数（`MusicSourceScheduler.recordProbeFailure`）已存在，可直接接线。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R117.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R116.md -->

## CHANGELOG_v2.6_R116

# R116：平台矩阵自检（每源 × 每平台真跑一次）

> 版本号仍 **2.6 / versionCode 26**，工具中心仍 125 项，无新增依赖 / 权限 / Service / 资产。

## 一、动机：上一轮的自检回答不了「QQ 几个源能用」

R113 的「全部自检」是**每源一次**：按 `tx → kw → kg → wy → mg` 顺序试，**第一个成功的平台就返回**。
它回答的是「这个源能不能播」，但在两个真问题上失明：

1. 用户问「我这三套源，QQ 到底几个能用？」——全部自检只报每个源自己命中的那个平台，
   星澜走 QQ、墨澜走 QQ 时看到的是两条「QQ 成功」，酷狗/网易云/咪咕 全在暗处；
2. 某个平台的源集体失效时，全部自检会在「第一个成功平台」那里提前返回，**这个平台的失败根本不会出现在任何一行输出里**。

矩阵要的就是这两点：把所有格子都点亮，再按平台横着看。

## 二、实现

### 1. `MusicSourceSelfCheck`：`runMatrix` / `probePlatform`

```
for 源 in 已安装源:
    engine = LxRuntime.engineFor(...)
    for 平台 in PLATFORM_LABELS:        // QQ / 酷我 / 酷狗 / 网易云 / 咪咕
        probePlatform(engine, metas, 源, 平台, "晴天", startedAt)
        onProgress("星澜 · QQ（2/15）")
```

- **串行**，理由与 R113 相同：并发会互抢上游限流，失败原因也会相互干扰；
- **只跑已安装源**：没获取的源没有脚本，探测无意义；
- 引擎创建失败 → 该源所有格子记「未探测 · 脚本未能加载，整源跳过」，不逐格重试；
- `probePlatform` 的四类结果与「全部自检」共用**同一套失败分类**
  （`encrypted_unsupported` / `timeout` / `empty` / `invalid_result` / 其它），避免两处口径漂移。

### 2. 平台别名归一（否则 QQ 会被拆成两列）

不同脚本把 QQ 写成 `tx` 或 `qq`、酷我写成 `kw` 或 `kuwo`（LX 协议历史遗留）。矩阵先按标签归一：

| 标签 | 别名 |
| --- | --- |
| QQ | `tx` / `qq` |
| 酷我 | `kw` / `kuwo` |
| 酷狗 | `kg` / `kugou` |
| 网易云 | `wy` / `netease` |
| 咪咕 | `mg` / `migu` |

列顺序固定为 `PLATFORM_LABELS`，不跟随脚本声明顺序——否则不同源排列不同，每次重跑排版都跳。

### 3. 分母口径：未声明 ≠ 失败

这是这轮唯一需要想清楚的产品判断。

```
QQ 2/2（星澜聚合音源 1180ms、墨澜聚合音源 5320ms）；未声明：宇宙音源
网易云 0/2（星澜聚合音源 脚本返回空、墨澜聚合音源 搜不到）
```

- 分母 = **声明了该平台的源数**；
- 压根没声明该平台的源（`lx.send` 里没有这个源）记在「未声明：…」，
  因为它属**覆盖范围**，不是故障；把它算失败会让人以为「5 个源里 3 个坏了」；
- 声明了但没实现 `musicUrl` 动作 → 计入失败，原因写「未实现取链」——这是脚本作者的责任；
- 失败原因压到 14 字以内（`shortReason`），否则 360dp 一行放不下。

### 4. 面板

- 位置：「更新全部 N / 全部自检」同一排动作行，新增「平台矩阵」，四者互斥禁用（矩阵运行中其它按钮全灰）；
- 运行中：`平台矩阵：星澜 · QQ（2/15）` 实时刷新，让人知道还在跑哪一格，而不是一个转圈；
- 结束：表头「矩阵：3 源 × 5 平台，每格一次真实搜索 + 取链」+ 每平台一行；点「收起矩阵」清空；
- 同时写一条 LX 日志（`summarizeMatrix` 一行），事后可翻。

## 三、代价（说清为什么单独一个按钮）

| 入口 | 请求量 | 回答 |
| --- | --- | --- |
| 全部自检 | ≈ 源数（每源到首个成功平台即停） | 这个源能不能播 |
| 平台矩阵 | ≈ 源数 × 5（每格一次搜索 + 一次取链） | 哪个平台有几个源能用 |

3 源时约 15 格、每格两次上游请求，串行跑完约半分钟到一分钟（上游快慢决定）。
所以**不做成「全部自检」的默认行为**，也不与其合并。

## 四、实测与验证（无编译条件下能做到的）

- `tools/test_round346_platform_matrix.py`：静态断言接口、别名表、分母口径、面板接线、退出后清空；
- 用 Python 复刻 `summarizeByPlatform` 的字符串逻辑跑样例输入，确认输出为
  `QQ 2/2（…）；未声明：宇宙音源` 这种形态（分母不含未声明项）；
- **未做**：真机跑矩阵（需要编译 + 已安装源 + 上游可用）。因此「矩阵在真机上耗时多久、360dp 下三个动作按钮是否换行」
  仍是未验证项。上游当日实测仅 QQ 可取链（R109 记录），真机上矩阵大概率呈现「QQ 有绿、其余红」，这是**上游状态**不是实现缺陷。

## 五、边界

1. 矩阵只证「此刻这一格能否取到可播地址」，不证「每首歌可播」；同一源不同曲目版权不同。
2. 只读公网搜索与脚本自身 `musicUrl`，不注入 Cookie / 会员凭据；QMCv2 加密地址仍拒播（不解密）。
3. 未做结果持久化到卡片（矩阵是一次性的诊断视图）；未做「每平台单独重试某一格」；未做导出。
4. 未新增依赖 / 权限 / Service / 资产；版本仍 2.6 / 26；工具中心 125 项；未运行 Gradle 编译与打包。

## 六、给下一轮的接口

- 想把矩阵结果留下来做趋势：`SelfCheckOutcome` 已带 `checkedAt`，加个 `matrix_history` 列表即可；
- 想单格重试：`probePlatform` 已是单格函数，只需把它从 `private` 放开并传 `source + platformLabel`；
- 想按平台给推荐（「QQ 用星澜、网易云用别的」）：`summarizeByPlatform` 的输出已含每平台耗时，可直接取最快者。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R116.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R115.md -->

## CHANGELOG_v2.6_R115

# R115：云端音源清单签名（ECDSA P-256 / 公钥内置 / fail closed）

> 版本号仍 **2.6 / versionCode 26**，工具中心仍 125 项，无新增依赖 / 权限 / Service / 资产。

## 一、动机：sha256 是自证的

R111 给清单加了 `sha256`：应用下载脚本后比对哈希，不符就换线路。它解决的是「清单 ↔ 脚本」一致。
但它把信任根留在了「清单仓库的写权限」上——**谁能改 `music-sources.json`，谁就能把自己的脚本哈希写进去**，
哈希校验照样通过。整条链 R111+R114 缺的正好是最前面那一段。

签名要补的就是这一段：把信任根从「GitHub 账号」换到**安装包里内置的公钥**。

```
内置公钥（随 APK） → 验签清单（.sig） → 清单里的脚本 sha256 → 下载到的脚本
```

三段都不可伪造：改清单要私钥，改脚本要撞哈希。

## 二、实现

### 1. `media/MusicCloudSignature.kt`（新文件，不引依赖）

| 成员 | 作用 |
| --- | --- |
| `PUBLIC_KEYS` | 内置公钥列表（X.509 SPKI base64），**第一个是当前主键**，轮换时新键排最前、旧键保留一个版本过渡 |
| `Result` | `SIGNED` / `BAD_SIGNATURE` / `NO_SIGNATURE` / `NO_KEY`：把「没签名」「签名不对」「公钥坏了」分开，才能给出可执行的提示 |
| `verify(text, signatureBase64)` | 对清单文本的 UTF-8 字节验签；逐把内置公钥试，任一把通过即 `SIGNED` |
| `keyFingerprint()` | 公钥 SHA-256 前 8 位（当前 `faca2206`），用于面板显示与文档核对 |
| `label(result)` | 面板文案 |

只用平台自带的 `Signature.getInstance("SHA256withECDSA")` + `KeyFactory.getInstance("EC")` + `X509EncodedKeySpec`，
**没有**引入 BouncyCastle 或任何加密库（测试里对 `org.bouncycastle` / `com.google.crypto` 有反向断言）。

签名格式选**分离签名**（同目录 `<清单>.sig`，单行 base64），不把签名塞进 JSON：
JSON 里塞签名会陷入「签名要不要包含签名字段」的鸡生蛋问题，分离文件没有这个坑。

### 2. `MusicCloudSources.readCatalog`：逐线路验签，fail closed

在「解析出条目」之后、「返回清单」之前插入：

```kotlin
val signature = MusicCloudSignature.verify(text, fetchCatalogText(signedUrl(target)))
if (signature != MusicCloudSignature.Result.SIGNED) {
    lastError = "清单" + MusicCloudSignature.label(signature) + " @ " + hostOf(target)
    continue
}
```

- 先解析再验签：格式都不对的线路没必要多花一次请求取 `.sig`；
- **一条线路不过就换下一条，全不过就回退代码内置的 `FALLBACK`**（`fromRemote=false`，`signature` 记为 `SIGNED`，
  因为它就在 APK 里，与公钥同级可信），并把逐线路原因带回 `signatureNote`；
- `signedUrl(url)` 把 `.sig` **插在查询串之前**：`...json?nocache=169…` 后面直接拼 `.sig` 会请求
  `...json?nocache=169….sig` 这种不存在的路径（R114 的 `nocache` 与 R115 的 `.sig` 正好会撞上）。
- `MusicCloudCatalog` 增 `signature` / `signatureNote`；`catalogLine()` 末尾追加签名结论，
  兜底清单显示「内置兜底（无需签名）」。

### 3. 面板：签名失败要看得见

`MusicEcosystemSheet` 在既有 `cloudNote` 之下加一条**仅当回退兜底且 `signatureNote` 非空**时出现的红字：

> 清单签名未通过（清单未签名（按策略不采用） @ raw.githubusercontent.com）。为避免被替换成伪造清单，
> 已用内置兜底清单；若你刚改过清单仓库，请重新执行 deploy/sign_catalog.sh 并上传 .sig。

为什么不并进 `cloudNote`：被拒签与「网络不可用」的处置完全不同——前者要人去看仓库，后者等会儿再试。

### 4. 维护端：`deploy/sign_catalog.sh`

```
bash deploy/sign_catalog.sh              # 签名 + 本地验签 + 指纹比对
bash deploy/sign_catalog.sh --publish    # 追加：上传 .sig + 线上回读验签
```

脚本把「改完清单忘记重签」这类事故尽量挡在本地：

1. 字节自检：**无 BOM、LF、合法 UTF-8**——带 BOM 或 CRLF 时，App 读成 String 再 `toByteArray(UTF_8)` 的字节与原文件不同，
   签名必然对不上；
2. `openssl dgst -sha256 -sign` 生成签名，立刻 `-verify` 自检；
3. **App 内置公钥指纹比对**：从 `MusicCloudSignature.kt` 抠出 base64 与本地公钥 DER 逐字节比，不一致直接报错退出
   （否则会「本地签得好好的，装机全灭」）；
4. `--publish` 上传 `contents/music-sources.json.sig`（已存在必须带既有 `sha`），然后按 raw / jsDelivr
   两条线上地址**下载清单+签名做真验签**。

> 关掉一个伪判据：线上回读**不比字节**。ECDSA 每次签名带随机数 k，重签同内容必然产生不同字节，两者都合法；
> 早期版本按 `cmp` 比对，重签一次就误报「CDN 旧副本」。现在只判「线上清单 + 线上签名能否用本地公钥验通」。

## 三、实测

本机 `openssl` + Python `cryptography` + `OpenJDK 11`（**只有 JRE，没有 javac**）。

| 项 | 结果 |
| --- | --- |
| 生成密钥 | P-256，私钥 227 B（chmod 600，只在 `~/.config/qingfeng/`，不进仓库），公钥 SPKI DER 91 B / base64 124 字符 |
| 分离签名 | 96 字符 base64 / DER 71 B（以 `MEUCIC…` / `0x30 0x45` 开头） |
| `openssl dgst -sha256 -verify` | **Verified OK** |
| Python `cryptography`（ECDSA P-256 + SHA-256，DER 签名） | 通过；把 `updated` 里一个字符改掉后**拒绝** |
| App 内置公钥拼接复原 | 与 `deploy` 公钥逐字节一致，DER 可解析为 `secp256r1` |
| 上传仓库 | `music-sources.json.sig` commit `da240c166b`（首次 `8fd8d41b12`） |
| 线上 raw 回读 | 200 / 96 B / **验签通过** · 清单与本地字节一致 |
| 线上 jsDelivr 回读 | 200 / 96 B / **验签通过** · 清单与本地字节一致 |
| 清单仓库 README | 新增「签名（自 R115 起强制）」一节：改完必须 `--publish`，否则所有用户回退兜底 |
| 静态核对 | `tools/test_round345_catalog_signature.py` 全 PASS（含内置公钥真解码、91 B SPKI、指纹与公告一致） |

## 四、未验证 / 边界（按约束如实列出）

1. **Kotlin 侧未编译**（用户未给编译许可；本机也只有 JRE 无 `javac`，无法跑等价 Java 程序）。
   因此 `Signature.getInstance("SHA256withECDSA") + KeyFactory EC + X509EncodedKeySpec` 这一路径属于**静态核对**：
   代码用的是 JCA 标准用法，签名格式为 DER（`0x30 0x45`，Java 默认接受的 ECDSA 编码），
   但「真机验签通过」需要等编译与装机验证。
2. **fail closed 的代价**：清单改完忘了重签 → 所有用户的云端清单一律失效、回退到 3 条内置兜底。这是有意选择
   （宁可少功能不可被替换），已写进仓库 README、脚本结尾提示与面板红字三处。
3. **未做**：签名对 `sources[].urls` 的逐脚本二次签名（脚本仍靠清单里的 sha256，属链内传递，不需独立签名）；
   公钥吊销/过期机制（当前只有轮换顺序）；`NO_KEY` 分支无实机复现路径。
4. 版本号仍 2.6 / versionCode 26，工具中心 125 项，未新增依赖 / 权限 / Service / 资产；
   未运行 Gradle 编译与打包，静态核对不能替代编译与真机验收。

## 五、给下一轮的接口

- 若要「按平台汇总自检」（如「QQ 3/3」）：`MusicSourceSelfCheck.runAll` 已有逐源 `outcomes`，只需在 `summarize` 外
  再加一层按平台分组，但要接受「5 平台 × N 源」的请求量翻数倍。
- 若要轮换公钥：新键 `PUBLIC_KEYS` 排最前 → 用新私钥重签并上传 → 旧键保留到用户覆盖安装完成后再删。
- 若要「未签名仍可用但标注」：把 `readCatalog` 里的 `!= SIGNED → continue` 改成 `!= BAD_SIGNATURE → continue`，
  但那样等于放弃这一轮的意义（任何 MITM 去掉 `.sig` 即可绕过），不建议。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R115.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R114.md -->

## CHANGELOG_v2.6_R114

# R114：音源管理闭环（清单强制刷新 / 防降级 / 回滚 / 删除 / 批量更新）

> 版本号仍 **2.6 / versionCode 26**，工具中心仍 125 项，无新增依赖 / 权限 / Service / 资产。

## 一、动机：这条线有个真实缺陷

R109–R113 把「云端清单 + 实时下载 + 校验 + 自检」做通了，但管理面是缺的，而且缺的正好是这套设计的立身之本：

1. **「改清单不用发版」在改完后的十几分钟里是假的。** R111 实测：改完 `music-sources.json` 后 raw 直连十余分钟仍返回旧版（CDN 边缘缓存），而 `loadCatalog` 恰好把 raw 排在首位。用户改了清单，打开应用看到的还是旧的，且界面没有任何线索说明「这是缓存」。
2. **卡片只有「获取/设主源」两个动作。** 清单滞后、被手动装了清单外新版时，点卡片会**把可用脚本降级**；想退回内置版本没有入口；想删掉本地脚本只能去下面「我的音源」列表里找。
3. **有新版时只能一条一条点。** 「全部自检」有了，「全部更新」没有。

## 二、实现

### 1. 强制刷新（唯一能「立刻」拿到新清单的手段）

`MusicCloudSources.readCatalog(context, force)`：`loadCatalog` 走 `force=false`，新增 `refreshCatalog` 走 `force=true`。强制刷新做三件事：

- `GithubAccel.invalidate(primary)`：清掉 10 分钟探活缓存（否则线路顺序还是旧的）；
- `purgeJsdelivr()`：GET 一次 `https://purge.jsdelivr.net/gh/qingfengOfficial/qingfeng-music-sources@main/music-sources.json`，然后把 jsDelivr 线路提到最前；
- raw 地址追加 `?nocache=<秒级时间戳>`。

**为什么不是 GitHub Contents API**（先写出来，避免下一轮又走一遍）：实测两次否决——
1. 本项目 `fetchUrlText` 固定发 `Accept: text/javascript, application/javascript, text/plain, */*`，API 直接回 **415 Unsupported Media Type**（带 token 也一样）；
2. 未认证限额 **60 次/小时按出口 IP 计**，本机一次探测就把 `x-ratelimit-remaining` 打到 0 并持续 403。

两条合计，它在真机上不是「慢一点」，而是「基本不可用」。jsDelivr purge 反而实测可用：200、`status=finished`、约 1.6s，随后取到 2436 B / SHA-256 `496e8ddf…`（与仓库一致）。

### 2. 线路与时间可观测

`MusicCloudCatalog` 新增 `origin / updated / fetchedAt / forced`；`catalogLine(catalog)` 生成一行：

```
清单：GitHub raw 直连 · 更新于 2026-12-26 · 读取于 12-26 19:52
```

「有没有变」按**清单全文 SHA-256** 判，而不是按 `updated` 日期——同一天改两次日期不变，按日期判会误报「与上次一致」。内容确实没变时追加提示：「清单内容与上次完全一致（updated=…，命中 …）；已请求 jsDelivr 清缓存 / jsDelivr 清缓存请求未成功。刚改过清单仓库时，raw 侧通常还要 5–10 分钟」。**只提示，不假装成功**。

### 3. 卡片动作闭环

`CloudSourceCard` 由「右侧竖排两个 TextButton」改为「底部横排动作行」，动作表由状态决定：

| 状态 | 主按钮 | 其他 |
|---|---|---|
| NOT_INSTALLED | 获取 | — |
| OUTDATED | 更新到 vX | 自检 / 设为主源 / 回滚到兜底 / 删除 |
| INSTALLED | 重新获取 | 自检 / 设为主源 / 回滚到兜底 / 删除 |
| LOCAL_NEWER | （无） | 自检 / 设为主源 / 回滚到兜底 / 删除 |

竖排改横排的原因很直接：三个按钮竖排会把卡片撑到近三行高，再加「回滚/删除」就必然把状态文字挤成省略号。

### 4. 防降级（本轮最重要的一条语义修正）

`stateOf` 新增 `LOCAL_NEWER`（本机版本 > 清单版本）。`install()` 前置比较：命中即返回失败「本机已装 vX，高于清单 vY；已阻止降级（清单可能滞后）」。要旧版必须显式走 `rollbackToFallback()`——它取 **代码内置 `FALLBACK` 的同 id 条目**下载（不是拿云端清单里那条重下，那等于没回滚），仍照常做 sha256 校验。

`removeInstalled()` 只删本机脚本、不动云端清单，确认文案明确写「不会改动云端清单」。

### 5. 更新全部

`outdatedClouds` 非空时出现「更新全部 N」，**串行**逐个 `install`，结束给「已更新 N 个音源到清单版本」或「成功 X，失败 Y（前两条原因）」。不并发：并发会互抢上游限流，失败原因也会串味（与 R113 全部自检同一取舍）。

## 三、验证

- `tools/test_round344_cloud_manage.py`：PASS。
- 回归：`test_round339 / 340 / 341 / 342 / 343` 与 `325–337` 全 PASS。
- 网络实测（2026-12-26）：

| 探测 | 结果 |
|---|---|
| `purge.jsdelivr.net` 本清单 | 200，`status=finished`，1563 ms |
| purge 后 jsDelivr 取清单 | 200，2436 B，SHA-256 `496e8ddfde0b10a5…`，`updated=2026-12-26` |
| raw 原样 / `+nocache` | 均 200、2436 B、同 sha（今日无旧缓存可复现，**未证明** nocache 生效） |
| GitHub API `Accept: application/javascript` | 未认证 403（`remaining=0`）；带 token 415 |

## 四、边界与已知噪声

- **未运行 Gradle、未装机、未真机点按**：底部动作行在 360dp 宽度下四个按钮是否换行、`更新全部` 串行时的耗时体感、强制刷新的 1.6s + 探活等待，都需真机看。
- raw 的 `nocache` 与 jsDelivr purge 是缓解手段，不是保证；本应用不持有仓库凭据，无法强制刷新 raw 缓存。
- 清单仍未签名：`sha256` 只保证「清单↔脚本」一致，清单仓库自身被改仍可指向任意脚本（是否加签名待定）。
- 测试断言口径修正：`strip_kotlin` 会抹掉字符串字面量内容（含中文），因此「文案存在」类断言必须查**原文**——`test_round342` 与 `test_round344` 已改为查 raw，旧写法等于永远通过。

## 五、改动文件

- `media/MusicCloudSources.kt`：`MusicCloudCatalog` 四字段、`LOCAL_NEWER`、`refreshCatalog/readCatalog(force)`、`purgeJsdelivr`、`withCacheBuster`、`originLabel`、`catalogLine`、`parseCatalogDocument`、`fallbackOf`、`install` 防降级 + `download` 拆分、`rollbackToFallback`、`removeInstalled`
- `media/MusicEcosystemSheet.kt`：强制刷新按钮、清单行、更新全部、卡片动作行、云端删除确认
- `ui/screens/OpenSourceScreen.kt`：新增 R114 分组（jsDelivr purge 公开服务 / raw 缓存穿透 / 防降级与回滚）
- `core/AppVersion.kt`：R114 公告
- `README.md`：R114 条目
- `tools/test_round344_cloud_manage.py`（新增）、`test_round339/341/342`（断言同步到 R114 实现）

<!-- CHANGELOG_END:CHANGELOG_v2.6_R114.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R113.md -->

## CHANGELOG_v2.6_R113

# R113：全部自检（一次跑完已安装音源，给一句汇总）

> 版本号仍 **2.6 / versionCode 26**，工具中心仍 125 项，无新增依赖 / 权限 / Service。

## 一、动机

R112 只能一个一个点：「这个能不能播」问三遍就得点三次，而且结果分散在各张卡片里，没法一眼比较，也没法把结论贴给别人。

## 二、实现

### 1. `MusicSourceSelfCheck.summarize(outcomes)`

把一批结果压成一句：

```
3 个源：2 通过（星澜 QQ 1180ms、墨澜 QQ 5320ms）；1 未通过（墨澜旧版：返回加密地址（QMCv2），本应用不解密）
```

- 只统计**本次真正跑过**的源，不写「整体可用」这种夸大结论；
- 未通过取 `detail` 前 40 字，避免汇总行过长；
- 空列表返回「没有可自检的音源（先获取或导入一个）」。

### 2. 面板：标题栏「全部自检」

`MusicEcosystemSheet` 的「云端音源」标题栏，在**存在已安装源**时出现「全部自检」：

- 串行执行（有意不并发）：一次点出 3 个源各打一次上游搜索 + 取链，并发容易触发上游限流，也让耗时互相干扰；
- 过程中标题栏显示「自检中…」、当前源卡片转圈，按钮禁用防重复点；
- 每个源跑完立刻 `record(...)` 落 `qf_self_check` + 写 LX 诊断日志，中途退出也不丢已完成的部分；
- 结束后 `importResult` 显示汇总，并往日志写一条「全部自检：…」（全通过记普通，有失败记警告）。

### 3. 边界

- 只跑**已安装**的源，未获取的源不会因为自检去下载脚本；
- 结论限定为「当前能否取到可播地址」，不代表每平台每首歌可播；
- 仍是只读公网搜索 + 脚本自身取链，不注入 Cookie / 会员凭据。

## 三、验证

| 检查 | 结果 |
| --- | --- |
| `tools/test_round343_selfcheck_all.py` | PASS |
| `test_round342` / `341` / `340` / `339` | PASS |
| `test_round325`–`337` 回归 | PASS |
| `lh validate` | 通过（146 节点 / 240 边） |
| 长任务门禁 `--can-stop` | `can_stop=YES` |
| `校验索引.py` | 通过 |

未运行 Gradle、未装机：串行耗时（3 源约 10–20s）、按钮禁用态、汇总文案换行都要真机看。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R113.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R112.md -->

## CHANGELOG_v2.6_R112

# R112：音源自检（真取链验证，几秒看出能不能播）

> 版本号仍 **2.6 / versionCode 26**，工具中心仍 125 项，无新增依赖 / 权限 / Service。

## 一、为什么做这个

前几轮把音源从「随包内置」改成「云端清单 + 实时下载」，又补了 sha256 与加密地址识别，但**「这个源到底能不能播」仍然只能靠放一首歌碰运气**：

- 诊断页（`MusicLxController.inspect`）只做脚本握手，**故意不搜歌、不取链**，所以矩阵里各平台一律显示「待测」；
- 测速面板要求「先播放一首歌」才有样例，新装源的人根本走不到这一步。

R112 用一个固定样例曲把整条链路跑通，结果直接给结论 + 原因。

## 二、实现

### 1. 新增 `media/MusicSourceSelfCheck.kt`

| 组成 | 说明 |
| --- | --- |
| `SelfCheckOutcome` | `sourceId/name/ok/headline/detail/platformId/urlHost/elapsedMs/checkedAt`，`oneLine()` 生成卡片摘要 |
| `run(context, source, keyword)` | 握手 → 选平台 → 取真实歌曲 → 调 `musicUrl` → 判定；失败不抛异常，按原因分类返回 |
| `runAll(context, sources)` | 批量（保留给「全部自检」用） |
| `record/lastLine/log` | 结果写 `qf_self_check`（按源 id 存一行摘要）+ 写既有 LX 诊断日志环形缓冲 |

链路细节：

1. `LxRuntime.engineFor(context, source)` 拿该源引擎；`lastSources` 为空 → 「脚本没有声明音源」。
2. 平台顺序 `tx/qq → kw → kg → wy → mg`；脚本没声明某平台就跳过并记原因。
3. `LxMusicResolver.search(平台, "晴天", 5)` 拿**真实歌曲 id**（不是硬编码 songmid，避免上游改 id 就永远失败）。
4. `LxMusicResolver.resolveUrl(engine, 平台, item, LxQualityPolicy.select("128k", meta.qualitys))`。
5. 成功：`ok=true`，headline = 「QQ 取链成功 1234ms」，detail = 曲目 / 音质 / 域名。
6. 失败：读 `engine.lastActionOutcome(平台, "musicUrl")` 翻成中文原因（见下）。

### 2. `LxJsEngine` 记录动作结局

新增 `lastOutcomes`（`sourceId|action` → `outcome`），在 `invokeSourceActionLocked` 写 trace 处同步写入；对外 `fun lastActionOutcome(sourceId, action = "musicUrl"): String?`。

这样自检能区分：`encrypted_unsupported`（加密地址）/ `timeout` / `empty` / `invalid_result` / 其它（后端失效或无版权）。

### 3. UI（`MusicEcosystemSheet`）

- 云端音源卡片：已安装时尾部出现「自检」按钮（进行中显示转圈，与安装共用 `CircularProgressIndicator` 位）。
- 点击后 `importResult` 先显示「正在自检…」，完成后显示一行结论；同时 `MusicSourceSelfCheck.record(...)` 持久化。
- 卡片状态行下方新增「上次自检：…」，打开面板时按当前源列表懒加载（`LaunchedEffect(lxSources)`）。

## 三、隐私与边界

- 只读公网搜索 + 脚本自身的取链接口；**不注入 Cookie、不带会员凭据、不上传任何信息**；不采集用户歌单。
- 样例曲是写死的「晴天」+ 128k：只验证「源能不能取到可播地址」，不代表每个平台/每首歌都能播。
- 结果为真机网络下的即时状态，上游后端随时可能变；卡片显示的是**上次自检**，不是"永久可用"。
- 「全部自检」逻辑（`runAll`）已备好，UI 暂只做单源自检，避免一次点出 3 个源 × 5 个平台的连环请求。

## 四、验证

| 检查 | 结果 |
| --- | --- |
| `tools/test_round342_music_selfcheck.py` | PASS |
| `test_round339` / `test_round340` / `test_round341` | PASS（清单/加速层/完整性未受影响） |
| `test_round325`–`337` 回归 | PASS |
| `lh validate` | 通过（145 节点 / 239 边） |
| 长任务门禁 `--can-stop` | `can_stop=YES` |
| `校验索引.py` | 通过 |

未运行 Gradle、未装机、未真机点「自检」——自检按钮的实际表现、样例搜索是否被墙、加密判定文案都要真机再确认。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R112.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R111.md -->

## CHANGELOG_v2.6_R111

# R111：音源清单独立仓库 + 脚本 sha256 校验 + 加密源识别（v2.6 / versionCode 26）

> 版本号仍为 **2.6 / versionCode 26**。本轮的判定标准是**可验证的取证**：清单在网络上真能取到、字节与本地一致，脚本哈希能对得上，加密结果被明确识别而不是当成可播地址。

## 一、清单仓库真正落地

| 项 | 内容 |
| --- | --- |
| 仓库 | `github.com/qingfengOfficial/qingfeng-music-sources`（public，默认分支 `main`） |
| 内容 | `music-sources.json`（清单）+ `README.md`（字段与更新约定） |
| 不做什么 | **不托管任何第三方脚本**，清单里只有上游原始地址与元信息，脚本在用户点击时才下载 |
| 为什么独立 | 安装包仓库 `qingfeng-kit` 只放 Release 资产；清单单独一个仓库，改条目不会碰到发行流程 |

应用侧 `MusicCloudSources.CATALOG_URLS` 顺序：

1. `https://raw.githubusercontent.com/qingfengOfficial/qingfeng-music-sources/main/music-sources.json`
2. `https://cdn.jsdelivr.net/gh/qingfengOfficial/qingfeng-music-sources@main/music-sources.json`
3. `https://raw.githubusercontent.com/qingfengOfficial/qingfeng-kit/main/music-sources.json`（仓库搬迁兜底）
4. 代码内 `FALLBACK`

`loadCatalog` 读主地址前先过 `GithubAccel.orderedUrls(...)`：raw 在部分网络直连不通时自动换镜线路，探活结果复用 10 分钟缓存。

## 二、脚本 sha256 校验（新增）

- `MusicCloudSource` 新增 `sha256: String?`；`parseCatalog` 读清单字段；`FALLBACK` 三条也内置了哈希。
- `install()` 顺序：取文本 → **比对 sha256** → `parseLxJs` 格式校验 → 落盘。哈希不符直接记「内容校验失败（上游可能已改动）@ 主机」并试下一条线路，**不会把未校验内容写进源列表**。
- 比对口径：脚本全文按 **UTF-8** 取 SHA-256，小写十六进制。实测三份脚本「原始字节哈希 == 解码再编码后哈希」，因此文本比对与字节比对等价。
- 云端音源卡片 meta 行显示「校验 `<前 8 位>`」，清单未带哈希时显示「未声明校验值」。

当前写入清单的哈希：

| id | 版本 | 字节 | SHA-256 |
| --- | --- | --- | --- |
| `lx_cloud_stellarwave` | 4.0.2 | 74,386 | `d186346cec8f813d…70eaf2` |
| `lx_cloud_molan` | 2.4.0 | 126,684 | `0caf26e8d20b6546…c8cc2e` |
| `lx_cloud_molan_old` | 2.3.0 | 88,879 | `9667af5501684e69…053dd2` |

## 三、加密源识别（不再误判为「结果不合法」）

`LxJsEngine` 的 JS 桥接 `__lx_call_async__` 原先只接受 `musicUrl`/`pic` 返回**字符串**，遇到 QMCv2 系返回 `{ url, ekey, qmc2_ekey, format }` 会整体丢成 `invalid_result`，日志里看不出原因。现在：

- JS 侧：对象形态若含 `url`，打包成 `{ url, encrypted }`（`encrypted` = 有 `qmc2_ekey`/`ekey`/`encrypted:true`）。
- 原生侧：`normalizeUrlResult()` 解包——**带加密标记一律不接受**（`url` 指向 .qmc2 加密文件，需要 ekey 解密，交给播放器只会得到放不出来的文件）；`isEncryptedUrlResult()` 让日志 outcome 记为 `encrypted_unsupported`，与 `invalid_result` / `timeout` / `empty` 区分开。
- 结论不变：**不解密、不破解**，只是把「为什么不播」说清楚。

## 四、验证记录

| 检查 | 结果 |
| --- | --- |
| 仓库 README/清单上传 | 清单 2436 B（含 sha256），commit `0fd3dcc0` |
| raw 直连（穿透缓存后） | 见下方「缓存实测」说明 |
| jsDelivr（purge 后） | 2436 B，SHA-256 `496e8ddfde0b10a5…`，与本地一致 |
| gh-proxy.com / gh-proxy.org / ghproxy.net 取清单 | 2436 B，哈希一致（说明仓库内容已生效，直连慢只是边缘缓存） |
| 三份脚本哈希 | 与清单 `sha256` 完全一致 |
| 静态测试 | `tools/test_round341_source_integrity.py` PASS；`test_round339`/`test_round340` 同步 PASS；325–337 回归 PASS |

**缓存实测（重要，写清边界）**：清单改完后，`raw.githubusercontent.com` 的边缘缓存会继续返回旧版本（实测约数分钟），`cdn.jsdelivr.net` 的 `@main` 最长可缓存 12 小时，需要 `https://purge.jsdelivr.net/gh/qingfengOfficial/qingfeng-music-sources@main/music-sources.json` 主动清理（本次已 purge 并验证为新版）。影响可控：旧清单只是少了 `sha256` 字段，应用按「未声明校验值」处理，不会误拦。

## 五、边界与未做

- 未运行 Gradle：没有编译、没有装机、没有真机验证；`normalizeUrlResult` 的加密判定、`sha256Hex` 的 UTF-8 口径、卡片文案都要真机再看一眼。
- 哈希是「清单 ↔ 脚本」的一致性校验，不是签名：清单仓库本身被改，仍可指向任意脚本。要更强保证需要 GPG 签名清单或内置公钥白名单，属于后续可选增强。
- `encrypted_unsupported` 只解决「说清楚」，不解密播放；QMCv2 系源在 QQ 上仍不可播。
- 版本号 2.6 / versionCode 26 不变，工具中心仍 125 项，无新增依赖 / 权限 / Service。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R111.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R110.md -->

## CHANGELOG_v2.6_R110

# CHANGELOG v2.6 R110 · GitHub 加速下载独立成功能 + 本地更新包

日期：2026-12-26
版本：v2.6 / versionCode 26（不变）
本轮三件事：① 把 GitHub 加速下载抽成可复用功能层；② 软件更新改成「先探活最快线路再下载」；③ 新增本地更新包，网站更新降为附属渠道。

## 1. GitHub 加速下载独立成功能（`update/GithubAccel.kt`，新增）

原来「前缀 + 原址」这套逻辑散在两处：`Updater.downloadSources()` 管更新包，`MusicCloudSources.candidateUrls()` 又抄了一遍。本轮合成一层：

```kotlin
data class AccelRoute(label, url, accelerated, latencyMs, probed, failure)
object GithubAccel {
    fun isAccelerable(url): Boolean          // raw.githubusercontent / github.com / release-assets / api.github.com …
    fun candidates(rawUrl): List<AccelRoute> // 6 条前缀 + 官方直连；非 GitHub 地址原样
    suspend fun rank(rawUrl, force): List<AccelRoute>   // 并发探活 → 最快优先，缓存 10 分钟
    suspend fun orderedUrls(rawUrl, force)
    suspend fun orderedDownloadSources(rawUrl, force)   // 给 UpdateDownloader 用
    fun cachedOrder(rawUrl): List<String>?              // 只读缓存，给限额敏感的 API 用
    fun legacySources(rawUrl)                // 不探活的固定顺序（展示/兜底）
    fun invalidate(rawUrl?)
}
```

探活细节：

- 每条线路发 `Range: bytes=0-1023` 的 GET，读到首包即计时（建连 2s / 读 4s 上限）；
- 200/206 且真读到字节才算可用 —— 只判 200 不够，有的代理会先 200 再返登录页/错误页；
- 429 / 403 / 404 / 空响应标记 `failure` 并排到末尾（**不剔除**，弱网下仍有机会）；
- 排序：可用按 `latencyMs` 升序 → 不可用（加速优先于直连）；
- 缓存 key 是原始 URL，10 分钟内复用；`invalidate()` 可手动清。

## 2. 软件更新改成「先探活再下载」

| 位置 | 改动 |
| --- | --- |
| `Updater.downloadSources()` | 改为 `GithubAccel.legacySources()`，保持旧签名 |
| `Updater.orderedDownloadSources(info, force)` | 新增，探活排序后的线路 |
| `Updater.fetchLatest()` | 优先用 `GithubAccel.cachedOrder(API_LATEST)`（已缓存则按最快线路请求 API），无缓存按原顺序。**有意不主动探活 API**：未认证限额 60 次/小时，探活一轮就是 7 个请求 |
| `UpdateDownloader.download()` | 下载前先发一条 `PREPARING`（"正在探测加速线路，选最快的一条…"），随后用 `orderedDownloadSources` 的线路顺序下载 |
| `UpdateDownloadController.start()` | 状态文案改为「正在探测加速线路…」/「发现断点，正在探测最快线路后续传…」 |
| `AutoUpdateDialog` | 加速卡文案改为「并发探活 6 条 + 官方直连，按最快下载，失败换下一条」，并提示本地包可优先 |

断点续传、Range 校验、签名校验（`UpdateApkVerifier`）、429/403 中文报错全部保持原样，只换线路选择策略。

## 3. 云端音源复用同一层（`media/MusicCloudSources.kt`）

- `candidateUrls()` → `GithubAccel.candidates()` 平铺去重（固定顺序）；
- 新增 `orderedUrls()` → `GithubAccel.orderedUrls()`（探活最快优先）；
- `install()` 改用 `orderedUrls()`，失败时把前 3 条线路的错误拼进提示；
- 面板文案改为「先探活加速线路选最快的，失败再换下一条、最后官方直连」。

这样「软件更新」和「云端音源」共用一张线路表，以后加/删前缀只改 `Updater.ACCEL_MIRRORS` 一处。

## 4. 本地更新包（`update/LocalUpdate.kt` + `update/LocalUpdateDialog.kt`，新增）

定位：**本地优先，网站更新作为附属渠道**。

- 扫描三处：应用更新缓存 `files/updates`、导入目录 `files/local_updates`、外部私有目录 `Android/data/<包名>/files/qingfeng-updates`；老权限下额外尝试 `Download/qingfeng-updates`，读不到就静默跳过。
- 解析：`PackageManager.getPackageArchiveInfo(path, GET_SIGNING_CERTIFICATES)` 读包内 `versionCode/versionName/签名`，再与已安装版本比较，得到 `NEWER / SAME / OLDER / FOREIGN`。
- 只放行「同包名 + 同签名」；`FOREIGN` 直接不显示安装按钮，避免被引导装错包。签名取不到时按放行处理，最终由系统安装器判定。
- 手选文件走 `ActivityResultContracts.OpenDocument()`，内容复制进 `files/local_updates` 后再解析（`content://` 不能直接给 `PackageManager` 读）。
- 安装：`FileProvider` + `ACTION_VIEW` + `application/vnd.android.package-archive`，与既有更新安装流程同一套；未授权时跳系统「安装未知应用」设置页。
- 不申请静默安装、不加新权限、不做后台自动替换。

UI 入口：

- 设置 → **本地更新包**（新条目）：列表显示包名文件、版本、大小、来源、状态（可更新 / 同版本可重装 / 旧于当前 / 不是本应用安装包），支持刷新、选择文件、安装。
- 设置 → **检查更新（网站 · 附属渠道）**：原检查更新逻辑保留，文案标明附属。
- 关于页「更新通道」改为「本地更新包优先；网站 GitHub Releases 为附属渠道」，并新增「加速下载」说明行。

## 5. 实测（非真机）

用与 `GithubAccel.rank()` 同规则的 Python 探针（`/home/user/.cache/qingfeng-r110/probe_accel.py`）并发探测同一条脚本地址：

```
OK   官方直连                  640 ms
OK   gh-proxy.com             867 ms
OK   ghproxy.net             1456 ms
OK   gh-proxy.org            1703 ms
OK   tvv.tw                  1811 ms
OK   gh.monlor.com           2395 ms
DEAD ghfile.geekertao.top     429
下载尝试顺序：官方直连 -> gh-proxy.com -> ghproxy.net -> gh-proxy.org -> tvv.tw -> gh.monlor.com -> ghfile.geekertao.top
```

结论：固定「前缀优先」在本机会多绕 200ms–1.7s；探活后顺序会变，也确实跳过了 429 的那条。反过来在直连被封的网络里，探活会把可用前缀排到最前 —— 这正是本轮要的行为。

## 6. 验证

- `python3 tools/test_round340_accel_local_update.py`：加速层/更新接线/本地更新/设置页/文档一致性断言，含线路排序与版本比较的 Python 镜像。
- `python3 tools/test_round339_cloud_sources.py`：R109 断言按新实现更新（`GithubAccel` 委托、8 条候选顺序）。
- `tools/test_round325`–`test_round337` 全 PASS。

## 7. 边界与未做

- **未运行 Gradle**（未获「允许编译」）：没有编译、装机与真机截图；探活排序、APK 安装、FileProvider 授权都需真机确认。
- 未做「下载中自动换更快线路」（会打断断点续传）；只做「开始前选一次最快」。
- 未做本地包的签名指纹持久化白名单；当前用系统签名比对。
- 未做本地目录自动监听（需用户点刷新/重开面板）。
- 未新增依赖 / 权限 / Service / 工具（仍 125 项），`versionCode 26` / `versionName "2.6"` 不变。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R110.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R109.md -->

## CHANGELOG_v2.6_R109

# CHANGELOG v2.6 R109 · 音源改为云端获取（不进安装包）

日期：2026-12-26
版本：v2.6 / versionCode 26（不变）
范围：音乐模块「音源生态」中的内置音源，从「随包 assets」改为「云端清单 + 运行时下载」，并在进入音乐模块时弹一次音源提醒；下载复用应用已有的 GitHub 加速线路。

## 为什么改

R108 把星澜 4.0.2 / 墨澜 2.4.0 / 墨澜 2.3.0 三份脚本放进了 `assets/lx_sources`（约 290 KB），随 APK 分发。问题有三：

1. 上游脚本一周可能改几版，随包脚本天生是旧的，想更新只能发新版；
2. 音源后端经常整条失效（本次实测当天酷狗、网易云全挂），内置一份等于把过期配置固化进安装包；
3. 三份脚本加起来把包体抬高，还要长期维护许可与来源说明。

按「在 GitHub 云端获取 js 音乐，进入音乐功能时弹音源导入提醒，不要本地化，实时拿最新」的要求，R109 全部改为云取。

## 做了什么

### 1. 云端清单（`media/MusicCloudSources.kt`，新增）

- `MusicCloudSource`：`id / displayName / version / author / license / platforms / note / urls / recommended`，只存元信息与 URL，**不含脚本字节**。
- `MusicCloudSources.CATALOG_URLS`：清单元数据放在 `qingfengOfficial/qingfeng-music-sources` 仓库的 `music-sources.json`（清单仓库与安装包仓库分开），GitHub raw 与 jsDelivr 两条地址。改 JSON 就能增删音源，不用发版。
- `MusicCloudSources.FALLBACK`：三条兜底（星澜 4.0.2、墨澜 2.4.0、墨澜 2.3.0），只写 URL。清单取不到时用它，保证离线/被墙仍可安装。
- `parseCatalog()`：`{"sources":[...]}` 解析，`id` 缺前缀自动补 `lx_cloud_`，URL 必须 http(s)，坏条目跳过而不是整份失败。
- `candidateUrls()`：对 GitHub 地址先拼 `Updater.ACCEL_MIRRORS` 的 6 条加速前缀，再拼官方直连；jsDelivr 等非 GitHub 地址原样保留。
- `install()`：逐条线路 `fetchUrlText` → `parseLxJs` 校验 → `MusicSourceStore.installRemoteScript()`；全失败时把前 3 条线路的错误拼进提示。
- `installRecommended()`：提醒弹窗的「一键获取推荐」用它，按传入清单装推荐项。
- `MusicSourcePromptPrefs`：`lx_prompt_snooze_until` 时间戳（now < until 才抑制），「稍后」= 3 天，`muteForever()` 留作永久静音。

### 2. 安装入口（`media/MusicSourceStore.kt`）

- 删除 `installBundledScript()` / `installBundledMolan()`（读 assets 的两个入口）。
- 新增 `installRemoteScript(context, text, sourceId, displayName, version, author, originUrl)`：空内容与 2 MB 上限校验 → `parseLxJs` → `copy(id=..., tag="云端", enabled=true)` → `upsertLxSource` → `setActiveLxSource` → `LxRuntime.closeEngine(source.id)`。
- 元信息以云端清单为准，不用脚本注释里的版本（上游注释常带后缀或滞后，会让「可更新」判断失真）。
- 固定 id 的好处：重复点「获取/更新」只是覆盖同一份脚本，不会在源列表里堆出多份。

### 3. 面板（`media/MusicEcosystemSheet.kt`）

- 「内置音源」分区整体改为「云端音源」：打开面板即 `loadCatalog` 读一次清单（失败退回兜底并显示原因），右上角按钮可手动「刷新清单」。
- 每条显示平台覆盖、许可、作者、清单来源（云端/兜底）与状态：「未获取 · 点击从云端获取」/「已获取 vX」/「云端有新版 vX，点击更新」，装好后可「设为主源」。
- 获取中按 id 单独转圈，不会锁死其他条目；成功后 `refreshLx()` 并回写提示。

### 4. 进音乐提醒（`media/MusicSourcePrompt.kt` 新增 + `MusicHomeScreen.kt` 接线）

- 触发条件：`MusicSourceStore.activeSources(context).isEmpty()` 且未在「稍后」冷却期内；判断挂在原有的 `LxRuntime.warmup(context)` 同一个 `LaunchedEffect` 里，避免二次进入重复弹。
- 弹窗讲清三件事：脚本是联网实时取的、不是安装包自带；不装也能用平台原生搜索；推荐项是哪两条（含许可）。
- 按钮：「一键获取推荐」（装完提示「可在音源生态里切换主音源」）与「稍后」（写 3 天冷却）。

### 5. 清理（不再本地化）

- 删除 `app/src/main/assets/lx_sources/{stellarwave_4.0.2,molan_2.4.0,molan_2.3.0}.js` 与空目录（约 290 KB）。
- 删除 `media/MusicBundledSource.kt`（R108 内置清单模型）。
- 公告、`README.md`、`THIRD_PARTY_NOTICES.md`、`OpenSourceScreen` 三条音源条目、两份 NOTICE 全部改写为「云端获取」口径；保留 `STELLARWAVE_MIT.txt` / `MOLAN_MIT.txt` 等许可文件（只讲许可与来源，不含脚本字节）。
- 删除 R108 的 `CHANGELOG_v2.6_R108.md`、`reports/ROUND338_*.md`、`tools/test_round338_*.py`（R108 方案已被本轮推翻，同时保留会造成文档自相矛盾）。

## 实测（非真机）

### 线路可用性（真实网络，复刻 `candidateUrls` 顺序）

| 目标 | gh-proxy.org | gh-proxy.com | gh.monlor.com | ghfile.geekertao.top | tvv.tw | ghproxy.net | 官方直连 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 星澜 4.0.2（74,386 B） | ✅ 1.37s | ✅ 0.95s | ✅ 1.10s | ❌ 429 | ✅ 2.85s | ✅ 1.98s | ✅ 0.33s |
| 墨澜 2.4.0（126,684 B） | ✅ 1.23s | ✅ 1.97s | ✅ 1.01s | ❌ 429 | ✅ 3.13s | ✅ 2.94s | ✅ 0.42s |

- 两条脚本经任一成功线路取回的字节与仓库一致（星澜 SHA-256 前 16 位 `d186346cec8f813d`，墨澜 `0caf26e8d20b6546`）。
- `ghfile.geekertao.top` 当日对未认证请求返回 429 —— 这正是要「逐条线路回退」而不是单线路硬编码的原因。
- 复现：`python3 /home/user/.cache/qingfeng-r109/probe/probe_cloud.py`。

### 云端清单

- 清单仓库已建：`github.com/qingfengOfficial/qingfeng-music-sources`（public，默认分支 main，只放一份清单 + 说明，不托管任何脚本）。
- 实测两条地址都取到 **2123 B、SHA-256 前 16 位 `8f9c4daf7f349788`、与本地 `deploy/music-sources.json` 字节一致**：raw 579 ms / jsDelivr 1205 ms。
- `CATALOG_URLS` 顺序：新仓库 raw → 新仓库 jsDelivr → 旧 `qingfeng-kit` 路径（仓库搬迁时的兜底），全部失败才用 `FALLBACK`。
- 主地址在读取前会先过 `GithubAccel.orderedUrls`：raw 在部分网络直连不通时自动换镜线路，探活结果复用 10 分钟缓存。

### 音源本身可用性（沿用 R108 结论，脚本未变）

Node 22 + 模拟 LX 沙箱 + 真实网络：星澜 QQ「晴天」128k 约 1.10 s 可取链；墨澜 2.3.0 QQ 约 5.4 s；墨澜 2.4.0 QQ 走 QMCv2 返回**对象** `{url, ekey, qmc2_ekey, format…}`，而 `LxJsEngine.__lx_call_async__` 只接受字符串，当前判失败；酷狗与网易云三个脚本当日全部失败。**不承诺酷狗/网易云可用**。

## 验证

- `python3 tools/test_round339_cloud_sources.py`：云端模型/Store/面板/提醒/资产清理/清单 JSON/线路顺序/版本比较全部断言（含 6 条加速前缀顺序与 `compareVersion` 行为镜像）。
- 全量静态回归：`tools/test_round325`–`test_round337` 保持 PASS；`test_round320`–`test_round324` 的 loop-state 断言属历史过时（R90–R94 写死 task_id），非本轮引入。
- `lh validate`：节点/边完整。

## 边界与未做

- **未运行 Gradle**（未获「允许编译」），因此没有编译、没有装机、没有真机截图；上述结论均为静态核对 + Node/网络实测，不能替代编译与真机验收。
- 清单 JSON 未发布；墨澜 2.4.1 上游未发布（仓库与 Release 最新为 2.4.0），只能用本地导入。
- 墨澜 2.4.0 的 QMCv2 对象返回与 `__lx_call_async__` 只认字符串的冲突未修，属运行时桥接问题，留单独一轮处理。
- 未新增依赖 / 权限 / Service / 工具（仍 125 项），`versionCode 26` / `versionName "2.6"` 不变。
- 云取脚本仍是「用户点一下才装」：没有做后台自动静默更新（避免用户不知情下换掉能用的源），也没有给脚本做签名校验（上游无签名体系）。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R109.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R107.md -->

## CHANGELOG_v2.6_R107

# 清风工具箱 v2.6 · R107 变更记录（2026-12-26）

## 主题：参考 Voyage 1.1.5 `music_search_*`（11 条）落地「音乐搜索增强」

### 新增
- `media/MusicSearchText.kt`：11 条 `music_search_*` 中文文案常量（`ALL_SOURCES` / `CLEAR` / `CLOSE` / `FOR` / `HINT` / `LOCAL` / `NONE` / `OPEN` / `PLACEHOLDER` / `SUGGEST` / `TRY_ALL`）。
- `media/MusicSearch.kt`
  - `MusicSearchLocalHit`：本机曲库命中快照（uri / title / artist / album / durationMs）。
  - `MusicSearchRules`：`forQuery`、`localSectionTitle`、`normalize`（忽略大小写与空格/标点）、`matchesLocal`（标题/歌手/专辑分词全命中）、`filterLocal`（标题完全匹配 > 前缀 > 包含 > 其他字段命中，同档按标题排序，默认上限 6 首）、`relatedQueries`（只取与关键词互相包含的历史/热搜词，去重且排除完全相同项，上限 8 条）、`shouldOfferAllSources`（非聚合平台返回 true）。

### 接线（`media/MusicSearchScreen.kt`）
- 搜索框：占位「搜索歌曲或歌手」、空输入提示「输入歌曲名或歌手名」、返回按钮描述「收起搜索」、清空按钮描述「清除」、搜索图标描述「搜索」。
- 平台栏：新增「全部平台」快捷筛选；切到聚合平台时持久化搜索平台并清空旧结果；已搜索过则自动用当前关键词重搜。
- 搜索结果：顶部显示「搜索“关键词”」；歌曲类型搜索同时过滤本机 MediaStore 曲库（首次搜索时扫描一次并缓存），展示「资料库中（N）」分区，点按直接以本地 Uri 进入播放页。
- 空结果：显示「未找到相关歌曲」+ 原平台说明；非聚合平台额外显示「可以试试同时搜索全部平台」并提供「全部平台」按钮一键重搜。
- 相关搜索：结果末尾以流式词片展示 `relatedQueries`，点按复用现有 `doSearch`。
- 在线搜索链路、搜索历史、热搜、联想、目录分类与既有播放逻辑不变。

## 边界与未做
- 在线搜索仍复用既有 `MusicApiClient` 链路；「全部平台」等价于既有聚合搜索平台，不新增接口、不并发直连多个平台。
- 本机曲库只读 MediaStore（复用 `scanAudioLibrary`），不申请新权限；扫描失败或为空时静默不显示资料库分区；不做本机音频内容识别。
- 相关搜索仅来自本机搜索历史与当前热搜，不额外联网生成；无相关词时不展示该分区。
- 不新增工具（工具中心仍 125 项）、依赖、权限、Service、资产；未复制 APK 代码或资源，未接入参考在线接口；版本仍为 2.6 / versionCode 26。
- 本轮**未运行 Gradle 编译 / 测试 / 打包**，静态核对（`tools/test_round337_music_search.py`）不能替代编译与真机验收。

## 静态验证
- `python3 tools/test_round337_music_search.py`
- 回归：`test_round329`–`test_round336`（R99–R106）。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R107.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R106.md -->

## CHANGELOG_v2.6_R106

# 清风工具箱 v2.6 · R106 变更记录（2026-12-25）

## 主题：参考 Voyage 1.1.5 `music_profile_*`（25 条）落地「听歌画像」

### 新增
- `media/MusicProfileText.kt`：25 条 `music_profile_*` 中文文案常量。
- `media/MusicProfile.kt`
  - `MusicProfileRank`、`MusicProfileBucket`、`MusicPortrait` 模型。
  - `MusicProfileRules`：`formatDays`（365 天以上显示「一年」）、`formatMinutes`、`formatPlays`、`formatPeak`、`sourceLabel`（本机 / 在线域名 / 其他）、`build` 聚合活跃天数、最长连续天数、播放次数、听歌分钟、完播率、跳过率、收听最多时段、星期分布、音源分布与 Top 5 歌手/歌曲；无会话返回空画像。
- `media/MusicProfileScreen.kt`：`QfTopAppBarBack` + 画像页；加载本机 `previewUsage.mediaSessions` 并用 `PlayHistory` 补标题/歌手；指标网格、最多时段卡片、最常听歌手/歌曲榜单、音源与星期分布条形图；「清除听歌数据」二次确认，说明本机模式无服务器请求，清除本机会话、最近播放、不感兴趣记录并重置每日推荐与喜欢的歌手/语种。
- 数据层扩展：`PreviewUsageDao.deleteMediaSessions()`（仅删除 `usageType = 'media'`）、`PreviewUsageRepository.clearMediaSessions()`、`PreviewUsageGateway.clearMediaSessions()` 默认返回 `false`。

### 接线
- `ui/QfRoutes.kt`：新增 `QfRoutes.MUSIC_PROFILE = "music_profile"`。
- `ui/MainScreen.kt`：新增 `QfRoutes.MUSIC_PROFILE` 路由渲染 `MusicProfileScreen`。
- `media/MusicMineScreen.kt`：新增「听歌画像」入口。

### 边界与未做
- 当前为无登录本机模式：`SIGNED_OUT` / `SIGN_IN` 文案仅保留在常量中，登录与云同步未接入；不伪造在线画像或服务器清除结果。清除确认文案在本机模式页面额外说明「不会请求服务器」。
- 画像只统计本机 Room `preview_usage` 的 media 会话；未上报数据；清除操作未删除 `preview_usage` 中 reader 类型记录。
- 清除失败（Room 删除异常）时保留本机记录、提示「清除失败，请稍后重试」；成功才重置推荐偏好并刷新页面。
- 不新增工具（工具中心仍 125 项）、依赖、权限、Service、资产；未复制 APK 代码或资源，未接入参考在线接口；版本仍为 2.6 / versionCode 26。
- 本轮**未运行 Gradle 编译 / 测试 / 打包**，静态核对（`tools/test_round336_music_profile.py`）不能替代编译与真机验收。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R106.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R105.md -->

## CHANGELOG_v2.6_R105

# 清风工具箱 v2.6 · R105 变更记录（2026-12-25）

## 主题：参考 Voyage 1.1.5 `music_dislike_*`（9 条）+ `music_feedback_*`（9 条）落地「不感兴趣原因与反馈管理」

### 新增
- `media/MusicDislikeText.kt`：9 条 `music_dislike_*` 文案常量。
- `media/MusicFeedbackText.kt`：9 条 `music_feedback_*` 文案常量。
- `media/MusicFeedback.kt`
  - `MusicDislikeReason`（不喜欢这首/不喜欢这位歌手/歌曲不对/音质差/听腻了）、`MusicFeedbackType`（歌曲/歌手）、`MusicFeedbackRecord`、`DislikeTarget`、`DislikeOption`。
  - `MusicDislikeRules`：歌曲 5 个原因选项与歌手专属原因；有效期（歌曲 7 天、音质差/听腻了 30 天、歌手 90 天）；到期时间文案；`reconcile` 到期后从每日推荐屏蔽集合中移除并丢弃记录。
  - `MusicFeedbackStore`：`qf_music_feedback` 本机 JSON 持久化（最多 300 条，损坏回退空列表）。
  - `MusicFeedbackController`：`add` 写入记录并同步每日推荐 `blockedTracks/blockedArtists`、把被屏蔽歌手从喜欢列表移除；`undo` 撤销记录并解除屏蔽；`reconcile` 清理过期记录与屏蔽项。
- `media/MusicFeedbackSheet.kt`
  - `MusicDislikeDialog`：歌曲可选 5 个原因，歌手仅确认对应原因；确认后关闭。
  - `MusicFeedbackSheet`：按歌曲/歌手分区展示暂不推荐记录、原因与「%s 前不推荐」到期时间，支持撤销并提示「已撤销 / 撤销失败，请稍后重试」。

### 接线
- `media/MusicDailyScreen.kt`：歌曲/歌手「不感兴趣」不再立即写入，改为打开原因确认对话框；确认后应用并提示「将减少此类推荐」；新增「暂不推荐」计数与「不感兴趣的内容」入口；清除学习记录时同步清空反馈记录。
- `media/MusicMineScreen.kt`：新增「不感兴趣的内容」入口与反馈面板挂载。

### 边界与未做
- 风格「不推荐」沿用既有即时切换，不进入反馈列表；仅歌曲与歌手反馈带原因、有效期与撤销。
- 存量无反馈记录的屏蔽项（如历史数据）不会自动到期，仍可在原入口移除；只有带反馈记录的屏蔽项按到期时间恢复。
- 反馈仅保存在本机 SharedPreferences，不联网、不上报。
- 不新增工具（工具中心仍 125 项）、依赖、权限、Service、资产；未复制 APK 代码或资源，未接入参考在线接口；版本仍为 2.6 / versionCode 26。
- 本轮**未运行 Gradle 编译 / 测试 / 打包**，静态核对（`tools/test_round335_music_dislike.py`）不能替代编译与真机验收。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R105.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R104.md -->

## CHANGELOG_v2.6_R104

# 清风工具箱 v2.6 · R104 变更记录（2026-12-25）

## 主题：参考 Voyage 1.1.5 `music_taste_*`（9 条）+ `music_onboarding_*`（8 条）落地「推荐偏好与首次引导」

### 新增
- `media/MusicTasteText.kt`：9 条 `music_taste_*` 文案常量。
- `media/MusicOnboardingText.kt`：8 条 `music_onboarding_*` 文案常量。
- `media/MusicTaste.kt`
  - `MusicTasteSettings`（喜欢的歌手、喜欢的语种、引导完成标记、更新时间）与 `sanitized()`。
  - `MusicTasteRules`：`qf_music_taste` 存储键、候选歌手汇总（来自最近播放、本地曲库与收藏）、合并到每日推荐偏好（避开已屏蔽歌手）、已选歌手/语种摘要、校验规则。
  - `MusicTasteStore`：JSON 读写（`commit()`）、`markOnboardingDone`。
- `media/MusicTasteSheet.kt`：首次引导与偏好设置面板（多选喜欢的歌手/语种、跳过、完成保存、打开听歌画像/偏好数据入口、保存失败提示）。

### 增强
- `media/MusicDailyPicks.kt`：新增 `DAILY_LANGUAGES`、`DailyPreferences.likedArtists/likedLanguages` 与 JSON 编解码；`inferDailyLanguage` 按标题/歌手/专辑关键词估算语种；推荐评分加入喜欢的歌手与语种加权；`MusicDailyStore.save` 改为 `commit()` 并返回 `Boolean`。
- `media/MusicDailyScreen.kt`：首次进入且未完成引导时自动打开引导面板；新增「推荐偏好」入口与画像卡片；清除听歌记录与学习结果时保留并重新合并推荐偏好。
- `media/MusicMineScreen.kt`：新增「推荐偏好」入口与面板挂载；从最近播放与收藏生成候选歌手。

### 边界与未做
- 语种仅按标题/歌手/专辑关键词估算，不做音频声学识别；偏好只保存在本机 SharedPreferences，不联网、不接入在线推荐服务。
- 首次进入每日推荐自动弹出引导；跳过即标记完成但不清空已选偏好。
- 不新增工具（工具中心仍 125 项）、依赖、权限、Service、资产；未复制 APK 代码或资源，未接入参考在线接口；版本仍为 2.6 / versionCode 26。
- 本轮**未运行 Gradle 编译 / 测试 / 打包**，静态核对（`tools/test_round334_music_taste.py`）不能替代编译与真机验收。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R104.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R103.md -->

## CHANGELOG_v2.6_R103

# 清风工具箱 v2.6 · R103 变更记录（2026-12-25）

## 主题：参考 Voyage 1.1.5 `music_lyrics_*`（69 条）落地「歌词样式与操作」

### 新增
- `media/MusicLyricsText.kt`：69 条 `music_lyrics_*` 中文文案常量（含无下划线的 `music_lyrics = 歌词` 标题）。
- `media/MusicLyrics.kt`
  - `MusicLyricsWeight`（常规/中等/粗体/特粗）、`MusicLyricsColorSource`（白色/封面取色/自定义）、`MusicLyricsFont`（系统/等宽/衬线/自定义）、`MusicLyricsStyle` 模型。
  - `MusicLyricsRules`：`qf_music_lyrics_style` 存储键、字号 14–40、行高 100–200%、字距 -1–4、当前行位置 0–4、景深模糊 0–24、翻译字号 10–24、音译字号 9–20、和声字号 9–24、滚动时长 0–600ms、6 个自定义 ARGB 颜色、样式摘要、当前行/非当前行字号、行高（sp）及 `resolveTypeface`。
  - `MusicLyricsStore`：样式 JSON 读写。
  - `LyricsFontImportResult` / `MusicLyricsFontStore`：导入字体复制到应用私有 `lyrics-fonts` 目录（单文件 ≤ 8MB），用 `Typeface.createFromFile` 校验，支持删除与解析；不申请存储权限。
- `media/MusicLyricsSheet.kt`：歌词样式设置面板（字号、字重、行高、字距、当前行位置、颜色与发光、景深模糊、边缘淡出、翻译/音译/和声字号、滚动时长、简洁歌词页、跨平台逐字歌词开关、自定义字体导入/删除、重置等）。

### 接线
- `media/MediaPlayerScreen.kt`：`LyricsPage` 接入 `MusicLyricsSheet` 与全部样式参数；`KaraokeWipeText` 支持 `fontFamily`、`lineHeight`、`letterSpacing`、`shadow`；新增复制歌词、导出、导入（TXT/LRC）、自定义字体导入/删除、歌词偏移入口；调用处传入 `onTogglePlay`。

### 边界与未做
- 和声字号只保存与回显；当前歌词模型没有单独标记和声行，不参与逐行渲染。
- 跨平台逐字歌词开关在面板中禁用并明确提示当前版本不会请求其他平台。
- 滚动动画时长用于当前行淡入/缩放与 `0` 值直接定位/正数平滑滚动的选择；列表平滑滚动沿用系统默认时长。
- 自定义字体导入只复制到应用私有目录并用 `Typeface.createFromFile` 校验，不新增存储权限。
- 不新增工具（工具中心仍 125 项）、依赖、权限、Service、资产；未复制 APK 代码或资源，未接入参考在线接口；版本仍为 2.6 / versionCode 26。
- 本轮**未运行 Gradle 编译 / 测试 / 打包**，静态核对（`tools/test_round333_music_lyrics.py`）不能替代编译与真机验收。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R103.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R102.md -->

## CHANGELOG_v2.6_R102

# 清风工具箱 v2.6 · R102 变更记录（2026-12-25）

## 主题：参考 Voyage 1.1.5 `music_account_*`（81 条）落地「平台账号工具与 Cookie 导入」

### 新增
- `media/MusicAccountText.kt`：81 条 `music_account_*` 中文文案常量（登录/退出/校验、二维码、网页登录、验证码与短信验证、错误文案、歌单导入、会员与安全验证等）。
- `media/MusicAccount.kt`
  - `MusicAccountMethod` / `CookieParseResult` / `MusicAccountVerifyState` 模型。
  - `MusicAccountRules`：15 类错误文案映射；平台登录方式清单（网页登录/导入 Cookie 为当前可用，App/概念版/QQ/微信扫码标为未接入）；二维码状态文案；安全验证提示/倒计时/短信指令文案；登录成功/导入进度/导入成功/导入失败文案；平台主机校验与登录态 Cookie 标记校验；Cookie 输入解析（Cookie 请求头、cookies.txt、JSON 对象/数组）；Cookie 脱敏；核实状态文案。
  - `MusicAccountStore`：`qf_music_account` 本机持久化（各平台核实状态与首选登录方式；不保存 Cookie 明文，Cookie 继续由既有仓库 Keystore AES-GCM 加密保存）。
  - `MusicAccountController`：`verify` 真实调用 `MusicAccountRepository.forceRefreshProfile` 核实登录（成功=登录有效，失败且仍有会话=暂时无法核实、登录信息已保留）；`importCookies` 解析后调用既有 `saveCookies`；`logout` 退出并写状态；错误统一映射。
- `media/MusicAccountSheet.kt`：平台账号工具面板（各平台登录/核实状态、核实登录、首选登录方式切换、Cookie 文本导入、退出二次确认、未接入方式说明）。

### 接线
- `media/MusicAccountCenterSheet.kt`：平台列表下方新增「平台账号工具」入口并挂载 `MusicAccountSheet`，面板操作后刷新平台列表/资料。

### 边界与未做
- 扫码登录（App/概念版/QQ/微信）、短信验证码与短信上行验证、账号密码登录**未接入**，面板只提供网页登录方式展示与导入 Cookie；相关状态/文案/解析规则已落模型，供后续接入。
- Cookie 输入支持三种常见文本格式并做主机/登录标记校验，解析失败直接展示统一错误文案，不打印或回显 Cookie 明文；「全部导入」只提供进度/结果文案工具，未新增一键导入全部平台歌单的流程（既有平台歌单浏览/下载/导入逻辑保持不变）。
- 不新增工具（工具中心仍 125 项）、不新增依赖/权限/Service/资产；未复制 APK 代码或资源，未接入参考在线接口；版本仍为 2.6 / versionCode 26。
- 本轮**未运行 Gradle 编译 / 测试 / 打包**，静态核对（`tools/test_round332_music_account.py`）不能替代编译与真机验收。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R102.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R101.md -->

## CHANGELOG_v2.6_R101

# 清风工具箱 v2.6 · R101 变更记录（2026-12-25）

## 主题：参考 Voyage 1.1.5 `music_lx_*`（107 条）落地「自定义音源检测、优选与运行日志」

### 新增
- `media/MusicLxText.kt`：107 条 `music_lx_*` 中文文案常量。其中 `music_lx.sealed_value` 参考原文含品牌词，按源码品牌禁用约束写入「加密格式」（**非逐字**，已在测试中说明唯一例外）。
- `media/MusicLx.kt`
  - `MusicLxSettings` / `MusicLxLogEntry` / `MusicLxQualityCell` / `MusicLxSourceCheck` 模型。
  - `MusicLxRules`：自动优选/固定使用模式与摘要、优选池计算（排除停用与手动退出项）、能力指纹与过期判定、加密格式后缀识别（mflac/mgg/qmc/tkm/xm，仅识别不破解）、导入链接校验、握手结果转音质矩阵（仅「可参与播放」来源保留「待测」，失败来源标失败，不伪造通过）、矩阵/统计/测速/日志/删除确认/更新提醒/延迟标签等文案、日志脱敏（token/key/cookie 与 URL 查询串）、日志环形追加与筛选。
  - `MusicLxStore`：`qf_music_lx` 持久化（模式、退出优选的源 id、检测时间/指纹、测速记录、日志容量），日志最多 500 条默认 200 条。
  - `MusicLxController`：调用既有 `LxRuntime.inspectCompatibility` 做脚本握手检测（不触发搜索/取链外部请求），逐源写运行日志，记录检测时间与指纹；读取 `MusicSourceHealthManager.summary` 统计。
- `media/MusicLxSheet.kt`：自定义音源详情面板（模式切换、脚本启用/设为主源/参与或退出优选、能力检测与重新测试、音质矩阵与耗时详情展开、测速结果/连续失败提示、协议日志筛选与清空确认、加密格式说明）。

### 接线
- `media/MusicEcosystemSheet.kt`：音源工作台新增「音质检测 · 运行日志」入口并挂载 `MusicLxSheet`。

### 边界与未做
- 本面板不实现脚本导入/删除/在线更新逻辑（沿用既有音源生态的导入、内置安装与删除）；仅新增检测、优选设置、统计与日志视图。
- 音质检测只执行现有 LX 脚本初始化握手与能力声明读取，**不搜索歌曲、不取链、不发外部 HTTP 请求**，因此各平台音质格不伪造「通过」，保持「待测」；失败来源按握手状态标「失败」。
- 测速按钮未提供真实取链测速（需正在播放歌曲与外部请求），仅展示既有健康统计；测速相关文案/模型已备但未发请求。
- 不新增工具（工具中心仍 125 项）、不新增依赖/权限/Service/资产；未复制 APK 代码或资源，未接入参考在线接口；版本仍为 2.6 / versionCode 26。
- 本轮**未运行 Gradle 编译 / 测试 / 打包**，静态核对（`tools/test_round331_music_lx.py`）不能替代编译与真机验收。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R101.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R100.md -->

## CHANGELOG_v2.6_R100

# 清风工具箱 v2.6 · R100 变更记录（2026-12-25）

## 主题：参考 Voyage 1.1.5 `music_sound_*`（94 条）落地「音效增强与十段均衡预设」

### 新增
- `media/MusicSoundText.kt`：94 条 `music_sound_*` 中文文案常量（均衡器 10 预设、压缩器/限幅器、3D 环绕、设备适配、动态模式、电平与重置等）。
- `media/MusicSound.kt`
  - `MusicSoundPreset` / `MusicSoundSettings` / `MusicSoundDeviceProfile` 模型。
  - `MusicSoundRules`：10 个十段 EQ 预设（平直/流行/摇滚/古典/电子/爵士/轻柔/低音/高音/人声）、3 个设备适配、5 个动态模式、压缩自动补偿估算、输出峰值估算、电平与状态摘要、参数钳制、重置自定义、与 `MusicEqualizerPreferences.Settings` 双向映射。
  - `MusicSoundStore`：`qf_music_sound` 本机持久化。
  - `MusicSoundController`：`importFromEqualizer` 从旧均衡器导入启用/预设状态，`apply` 保存后写入 `MusicEqualizerPreferences` 并调用 `MusicEqualizerHub.reapply()`，让所选 EQ 预设通过现有系统 `Equalizer` 真实生效。
- `media/MusicSoundSheet.kt`：音效增强面板（总开关、10 个均衡预设、设备适配、动态模式、压缩器开关与自动补偿/阈值/比率/启动/释放回显、限幅器天花板、3D 环绕与强度、估算电平、重置二次确认、部分效果暂不支持说明）。

### 接线
- `media/MusicEqualizerSheet.kt`：顶部新增「音效增强」入口，关闭音效增强面板后重读均衡器状态，保持原有 10 段滑杆与预设行为。

### 边界与未做
- 真实 DSP 仅有现有 Android 系统 `Equalizer` 十段增益与前级；压缩器、限幅器、3D 环绕、设备适配、声场/电平等只保存配置与界面回显，**没有新增音频引擎或依赖，不产生实际压限/环绕处理**；面板内已明确显示「此音效的部分效果暂不支持」。
- 「音效增强」的峰值/电平为设置估算，不是实时音频测量；重置自定义保留设备适配与电平开关并关闭音效。
- 不新增工具（工具中心仍 125 项）、不新增依赖/权限/Service/资产；未复制 APK 代码或资源，未接入参考在线接口；版本仍为 2.6 / versionCode 26。
- 本轮**未运行 Gradle 编译 / 测试 / 打包**，静态核对（`tools/test_round330_music_sound.py`）不能替代编译与真机验收。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R100.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R99.md -->

## CHANGELOG_v2.6_R99

# 清风工具箱 v2.6 · R99 变更记录（2026-12-25）

## 主题：参考 Voyage 1.1.5 `music_local_*`（112 条）落地「本机音乐库设置与筛选」

### 新增
- `media/MusicLocalText.kt`：112 条 `music_local_*` 中文文案常量（扫描、文件夹、标签、补全、排序、字段、权限提示等），源码层无参考品牌词。
- `media/MusicLocal.kt`
  - `MusicLocalTab` / `MusicLocalSort` / `MusicLocalSettings` / `MusicLocalTrackInfo` 纯模型。
  - `MusicLocalRules`：时长文案、格式识别与无损判断、MP3/FLAC/M4A 可写标签判断、最短时长档位（0/15/30/60 秒）、文件夹规范化与隐藏判定、过滤排序、完整度与补全需求、补全/扫描/导入/写标签/上次扫描文案、歌词来源、制作行识别、覆盖既有信息决策与清空在线信息。
- `media/MusicLocalStore.kt`：`qf_music_local` 本机持久化（自动扫描、系统媒体库扫描、最短时长、隐藏文件夹、补全统计、扫描时间与数量、覆盖已有信息、补全后写标签），支持隐藏/恢复文件夹、记录扫描与补全统计。
- `media/MusicLocalSheet.kt`：本地音乐设置面板（扫描开关、最短时长、隐藏文件夹输入与恢复、补全统计、覆盖已有信息/补全后写入文件、在线匹配隐私说明、上次扫描时间）。

### 接线
- `media/MusicLibraryScreen.kt`：顶栏新增「本地音乐设置」入口并挂载 `MusicLocalSheet`；扫描成功后记录扫描时间/数量；列表按最短时长与隐藏文件夹过滤，设置关闭面板后立即刷新。

### 边界与未做
- 系统媒体库扫描沿用既有 `MediaStore` 扫描与权限流程；不新增 SAF 文件夹授权/导入文件选择器 UI，不新增写标签、写封面、在线补全调度、自动扫描监听器与封面/歌词读取逻辑；相关文案与规则已落模型，实际批量写入与自动补全留待后续轮次。
- 「自动扫描」「补全后写入文件」仅保存开关，未接入系统媒体变化监听或文件写回；在线匹配隐私说明仅展示，不改既有单曲联网匹配链路。
- 不新增工具（工具中心仍 125 项）、不新增依赖/权限/Service/资产；未复制 APK 代码或资源，未接入参考在线接口；版本仍为 2.6 / versionCode 26。
- 本轮**未运行 Gradle 编译 / 测试 / 打包**，静态核对（`tools/test_round329_music_local.py`）不能替代编译与真机验收。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R99.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R98.md -->

## CHANGELOG_v2.6_R98

# 清风工具箱 v2.6 · R98 变更记录（2026-12-25）

## 主题：参考 Voyage 1.1.5 `music_status_*`（25 条）落地「状态栏歌词」与播放状态文案

### 新增
- `app/src/main/java/com/toolbox/allinone/media/MusicStatus.kt`
  - `MusicStatusText`：25 条 `music_status_*` 中文文案逐字（播放失败 / 未选用音源 / 状态栏歌词 / 包含专辑名称 / 投放时显示 / 已连接，接口版本 %1$d / 隐藏制作信息 / 显示状态栏歌词 / 跟随歌词偏移 / 逐字歌词 / 未检测到 SuperLyric / 状态栏偏移 / SuperLyric 版本过低… / 重新检测 / 恢复状态栏歌词的默认设置？ / 内容 / SuperLyric 服务 / 正在显示 / 无歌词时显示歌名 / 需要 Android 8.0 及以上版本 / 网络连接失败 / 暂无可用音源 / 插件不可用 / YouTube 拒绝播放 / 连不上 YouTube），另加自有操作文案。
  - `MusicStatusErrorKind` + `MusicStatusRules.errorText`：7 类播放状态错误文案统一映射。
  - `MusicStatusSettings` + `MusicStatusRules`：设置清洗（偏移 ±40dp、步进 4）；`isCreditLine` 识别作词/作曲/编曲/制作/混音/母带/Lyricist/Composer/OP/SP 等；`displayLineIndex` 隐藏制作信息时跳过制作行；`displayLineText` 逐字歌词按 `LyricWord.startMs` 取已唱前缀（无逐字时间回退整行）；`statusBarText` 应用开关、投放开关、歌词偏移与歌名回退；`notificationTitle` 可选追加专辑名；`offsetLabel`。
- `app/src/main/java/com/toolbox/allinone/media/MusicStatusStore.kt`：`qf_music_status` 本机持久化（9 个键）与恢复默认。
- `app/src/main/java/com/toolbox/allinone/media/MusicStatusController.kt`
  - `SuperLyricProbeStatus` / `SuperLyricProbe` / `probeSuperLyric`：API 26 以下提示不支持；用 `ServiceManager` 反射只读探测 `super_lyric.v4`（已连接，接口版本 4）与旧 `super_lyric` / 已安装 `com.hchen.superlyric`（版本过低）；否则未检测到。**不新增 AIDL/依赖，不绑定、不向第三方服务发布歌词**。
  - `applySettings` / `resetSettings`：保存设置并立即刷新状态栏通知，开启时后台补取当前歌曲歌词。
  - `MusicStatusLyricRuntime`：内存保存当前歌曲歌词；按 URL 反查歌曲 ID，读 `MusicLyricsCache` 或 `lyricDetailedAny` 并 `parseMerged` 合并；歌词页加载时同步。
  - `MusicStatusNotifier`：独立常驻通知（通道 `music_status_lyric`，ID 1002，小图标 `ic_notify_music`，点击跳播放页），签名不变时跳过 `notify`；关闭/无内容时取消并更新 `isShowing`。
- `app/src/main/java/com/toolbox/allinone/media/MusicStatusSheet.kt`：SuperLyric 服务状态卡与「重新检测」、「内容」7 个开关（显示状态栏歌词 / 包含专辑名称 / 投放时显示 / 隐藏制作信息 / 逐字歌词 / 跟随歌词偏移 / 无歌词时显示歌名）、状态栏偏移步进、恢复默认确认对话框、「正在显示」标记、关闭。

### 接线
- `data/media/MediaPlaybackRepository.kt`：`publish()` 每 500ms tick 调用 `MusicStatusNotifier.update`，切歌时后台 `MusicStatusLyricRuntime.loadForTrack`。
- `media/MediaPlayerScreen.kt`：歌词页拿到歌词后同步到 `MusicStatusLyricRuntime`。
- `media/MusicMineScreen.kt`：「你的音乐」新增「状态栏歌词」入口并挂载面板。

### 公告 / 文档
- `core/AppVersion.kt`：`ANNOUNCEMENT_BODY_2026_12_25_R98` + 公告 `v2_6_music_status_lyrics_r98_2026_12_25`（位于 R97 之上）。
- `ui/screens/OpenSourceScreen.kt`：新增 R98 分组并置顶。
- `README.md`：标题更新 R98，新增 R98 条目与文档链接。

### 边界与未做
- 不新增工具（工具中心仍 125 项）、不新增依赖 / 权限 / Service / 资产；版本仍为 2.6 / versionCode 26。
- SuperLyric 仅只读探测服务，不引入 `SuperLyricApi` 依赖或 AIDL，不向 SuperLyric 应用发布歌词；「已连接，接口版本」依据 `super_lyric.v4` 服务名，不调用 `getApiVersion`。
- 「状态栏偏移」仅保存并回显，Android 通知无法调整状态栏垂直位置。
- 「投放时显示」仅保存开关，当前无投放/投屏状态检测，运行时按非投放处理。
- 「逐字歌词」对含 `words` 的 YRC/QRC 行按逐字时间取已唱前缀，普通 LRC 回退整行；通知每 500ms tick 更新，非逐帧动画。
- 7 条播放错误文案以 `MusicStatusText` / `MusicStatusRules.errorText` 统一映射，本轮不改变既有播放错误提示链路。
- 本轮**未运行 Gradle 编译 / 测试 / 打包**，静态核对（`tools/test_round328_music_status.py`）不能替代编译与真机验收。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R98.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R97.md -->

## CHANGELOG_v2.6_R97

# 清风工具箱 v2.6 · R97 变更记录（2026-12-25）

## 主题：参考 Voyage 1.1.5 `music_background_*`（20 条）落地「后台播放」

### 新增
- `app/src/main/java/com/toolbox/allinone/media/MusicBackground.kt`
  - `MusicBackgroundText`：20 条 `music_background_*` 中文文案逐字（自启动 / 为本应用开启自启动 / 忽略电池优化 / 点按允许，减少后台播放被系统中断 / 已允许 / 系统未允许播放服务在前台运行… / 「「%1$s」通知已关闭… / 应用详情 / 允许本应用在后台运行 / 播放通知 / 点按开启… / 已开启 / 后台播放正常 / 播放时通知栏与锁屏显示播放控制… / 省电策略 / 在应用详情中选择「无限制」 / 后台播放受限 / 后台播放可能被系统中断… / 所需设置 / 后台播放），另加自有「刷新状态 / 关闭 / 音乐播放」。
  - `MusicBackgroundState` + `MusicBackgroundRules`：通知总开关、播放通道、忽略电池优化、系统后台限制四项健康判定；状态标签/说明、通知与电池优化标签、通道关闭提示、`pendingSteps` 所需设置摘要。
- `app/src/main/java/com/toolbox/allinone/media/MusicBackgroundController.kt`
  - 读取真实状态：`NotificationManager.areNotificationsEnabled()`、`getNotificationChannel("media_playback")` 重要性、`PowerManager.isIgnoringBatteryOptimizations(packageName)`、`ActivityManager.isBackgroundRestricted`；全部 `runCatching` 回退。
  - 跳系统设置：应用详情、应用通知设置、通知通道设置、忽略电池优化设置页；自启动无统一入口，回退应用详情。
- `app/src/main/java/com/toolbox/allinone/media/MusicBackgroundSheet.kt`：状态卡、「所需设置」摘要、播放通知/忽略电池优化/省电策略/自启动/应用详情五个可点行、通道关闭错误提示、前台服务受限说明、刷新状态与关闭。

### 改动 / 接线
- `media/MusicPlaybackService.kt`：`CHANNEL_ID` 由 `private` 改为公开 `const val`（值仍为 `media_playback`），供状态查询复用；通知与播放逻辑不变。
- `media/MusicMineScreen.kt`：「你的音乐」新增「后台播放」入口并挂载面板。

### 公告 / 文档
- `core/AppVersion.kt`：`ANNOUNCEMENT_BODY_2026_12_25_R97` + 公告 `v2_6_music_background_r97_2026_12_25`（位于 R96 之上）。
- `ui/screens/OpenSourceScreen.kt`：新增 R97 分组并置顶。
- `README.md`：标题更新 R97，新增 R97 条目与文档链接。

### 边界与未做
- 不新增工具（工具中心仍 125 项）、不新增依赖 / 权限 / Service / 资产；版本仍为 2.6 / versionCode 26。
- 不申请 `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`、不直接拉起系统豁免弹窗，仅跳系统设置页由用户手动允许。
- 自启动无统一系统入口，当前跳应用详情页，需用户在厂商自启动/权限管理中手动开启；未接入任何厂商私有接口。
- 系统未允许前台服务时仅展示 `music_background_blocked_text` 说明，不改变现有前台服务与通知逻辑。
- 本轮**未运行 Gradle 编译 / 测试 / 打包**，静态核对（`tools/test_round327_music_background.py`）不能替代编译与真机验收。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R97.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R96.md -->

## CHANGELOG_v2.6_R96

# 清风工具箱 v2.6 · R96 变更记录（2026-12-25）

## 主题：参考 Voyage 1.1.5 `music_import_*`（16 条）落地「导入歌单」

### 新增
- `app/src/main/java/com/toolbox/allinone/media/MusicImport.kt`
  - `MusicImportText`：逐字保留 16 条 `music_import_*` 中文文案（导入其他歌单 / 自动识别 / 导入歌单 / 暂不支持此类溪语歌单链接，请使用歌单编号 / 未能识别该链接 / 歌单不存在或未公开 / 请选择歌单所在平台 / 分享链接或歌单编号 / 打开歌单 / 粘贴 / 平台 / 已获取 %1$d / %2$d 首 / 识别歌单 / 正在识别 / 导入歌单 / 更新歌单），并补自有面板文案（关闭 / 已导入歌单 / 已导入 / 已更新 / 删除 / 已删除 / 未找到可播放音源 / 播放失败 / 正在准备播放 / 歌单为空 / 登录提示）。
  - `MusicImportPlatform`：网易云音乐 / QQ 音乐 / 酷我音乐 / 酷狗音乐 / 哔哩哔哩音频 / 汽水音乐 六平台；`MusicImportRules` 实现分享文本取 URL、域名识别平台、`? / & / #` 参数解析、各平台歌单 ID 提取、纯编号与错误文案。
- `app/src/main/java/com/toolbox/allinone/media/MusicImportRepository.kt`
  - `MusicImportStore`：`qf_music_imports` 本机保存（最多 30 个歌单 × 每个 500 首，按平台+ID 更新并置顶）。
  - `MusicImportRepository.fetch`：网易云走 `MusicApiClient.playlistDetailPageAny` 公开歌单；其他平台复用 `MusicAccountRepository` 的登录态与桥接歌单/曲目读取；进度回调 `已获取 x / y 首`，错误统一为「歌单不存在或未公开」。
  - `resolvePlayable`：先 `rememberAccountTrack`（支持网易云/QQ 原生 ID），否则按标题+歌手归一化搜索匹配；无结果返回「未找到可播放音源」。
- `app/src/main/java/com/toolbox/allinone/media/MusicImportSheet.kt`：平台筛选（自动 + 6 平台）、输入/粘贴/识别/进度/错误、结果卡导入/更新/打开、已导入列表、详情 `LazyColumn` 点曲播放、导入其他歌单、删除、关闭。

### 接线
- `media/PlaylistScreen.kt`：「我的歌单」操作栏新增「导入歌单」按钮并挂载 `MusicImportSheet`。
- `media/MusicMineScreen.kt`：「你的音乐」新增「导入歌单」入口并挂载面板。

### 公告 / 文档
- `core/AppVersion.kt`：新增 `ANNOUNCEMENT_BODY_2026_12_25_R96` 与公告 `v2_6_music_import_r96_2026_12_25`（位于 R95 之上）。
- `ui/screens/OpenSourceScreen.kt`：新增 R96 分组并置顶。
- `README.md`：标题更新 R96，新增 R96 条目与文档链接。

### 边界与未做
- 不新增工具（工具中心仍 125 项）、不新增依赖 / 权限 / Service / 资产；版本仍为 2.6 / versionCode 26。
- 网易云公开歌单免登录；其余平台需先登录并配置可信账号桥接，未登录/未公开统一提示「歌单不存在或未公开」。
- 短链（如 163cn.tv、c6.y.qq.com）不做网络跳转解析，提示「未能识别该链接」；酷狗不支持的分享链接提示「暂不支持此类溪语歌单链接，请使用歌单编号」，可改填编号。
- 网易云单次取前 200 首（`playlistDetailPageAny(id, 200)`），其它平台读取桥接返回曲目，存储统一上限 500 首；导入歌单保存在独立本机列表，不写入本地歌单 URI 列表；打开后按单曲点击播放，不做整单队列预取。
- 本轮**未运行 Gradle 编译 / 测试 / 打包**，仅完成源码静态核对（`tools/test_round326_music_import.py`）与文案/接线/括号配平检查，不能替代编译与真机验收。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R96.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R95.md -->

## CHANGELOG_v2.6_R95

# 清风工具箱 v2.6 · R95 更新日志（Voyage 1.1.5 收听提醒）

- 版本号保持 **v2.6 / versionCode 26**；工具中心仍为 **125 项**（未新增工具）。
- 主题：参考 Voyage 1.1.5 `music_reminder_*` 共 **18 条**中文文案语义，落地歌单「收听提醒」；为自有 Kotlin/Compose 实现，未复制 APK 内代码或资源。
- 本轮未新增依赖 / 权限 / Service / 资产；按约束 **未编译 / 未打包（未运行 Gradle）**，静态核对不能替代编译与真机验收。

## 新增

- `app/src/main/java/com/toolbox/allinone/media/MusicReminder.kt`
  - `MusicReminderText`：18 条参考文案逐字落地，另有提前分钟、通知正文、总览空态等清风自有文案。
  - `MusicReminderRepeat`：仅一次 / 每天 / 工作日 / 周末（1=周一…7=周日）。
  - `MusicReminder`：歌单 ID、标题、时/分、重复方式、仅一次日期（`dateEpochDay`）、提前分钟（0–60，预设 0/5/15/30）、启用、创建时间与 `triggerAt`。
  - `MusicReminderRules`：清洗、重复/提前标签、下一次触发时间（仅一次按指定日期，重复最多向后找 8 天，触发时间 = 事件时间 − 提前分钟）、过期判定、`previewText`（将于 … 提醒）、`nextText`（下次提醒 …）、`repeatingText`、通知正文与状态文本。
- `app/src/main/java/com/toolbox/allinone/media/MusicReminderStore.kt`
  - `MusicReminderStore`：本机 `qf_music_reminders` SharedPreferences JSON 持久化（`reminders` 数组），支持读取、按 ID 查询、有效列表、保存、移除、触发后推进（仅一次移除，重复重算下一次）与开机重排。
  - `MusicReminderScheduler`：`AlarmManager` 调度；Android 12+ 且有精确闹钟权限时 `setExactAndAllowWhileIdle`，否则回退 `setAndAllowWhileIdle`；取消时移除对应 PendingIntent。
  - `MusicReminderReceiver`：`exported=false`，仅处理本应用 `com.toolbox.allinone.action.MUSIC_REMINDER` 显式广播；校验提醒仍存在且启用，经既有 `StatusNotifier` 发出「收听提醒」通知（`Feature.MUSIC`，跳转 `music_library`），随后推进下一次提醒或移除仅一次提醒。
- `app/src/main/java/com/toolbox/allinone/media/MusicReminderSheet.kt`
  - 歌单详情面板：日期（仅一次）、时间、重复、提前通知、实时预览与过期提示；保存写入存储并调度，可取消已有提醒；保存成功/失败/取消均有就地提示。
  - `MusicRemindersSheet`：音乐「我的」页总览，列出有效提醒、下次提醒、重复标注，支持打开对应歌单或取消提醒。

## 修改

- `media/PlaylistScreen.kt`：歌单详情操作栏新增「收听提醒」按钮；显示当前歌单的下次提醒；挂载 `MusicReminderSheet` 并在变更后刷新。
- `media/MusicMineScreen.kt`：「你的音乐」新增「收听提醒」入口（显示提醒数量），挂载 `MusicRemindersSheet`，点「打开歌单」进入对应歌单详情。
- `clock/BootReceiver.kt`：开机 / 应用更新 / 精确闹钟权限变化后，除闹钟外调用 `MusicReminderStore.rescheduleAfterBoot(context)` 重排收听提醒。
- `AndroidManifest.xml`：注册 `.media.MusicReminderReceiver`（`android:exported="false"`），**未新增任何权限**。
- `core/AppVersion.kt`：新增 `v2_6_music_reminder_r95_2026_12_25` 公告与正文。
- `ui/screens/OpenSourceScreen.kt`：置顶 R95 参考说明分组。
- `README.md`：版本头更新为 R95，新增 R95 条目与文档链接。

## 配置与数据

- 新增本机偏好文件：`qf_music_reminders`（键 `reminders`，JSON 数组）。
- 复用既有权限：`POST_NOTIFICATIONS`、`SCHEDULE_EXACT_ALARM`、`RECEIVE_BOOT_COMPLETED`；无精确闹钟权限时系统可能延后触发。
- 复用既有「工具状态」通知渠道（`qingfeng_status`），不新建通知渠道。

## 明确限制

- 纯本机提醒与调度，不联网；只提醒，不自动播放歌单。
- 仅支持歌单维度提醒；每个歌单保留一个提醒（再次保存即更新）。
- 提醒触发后仅一次直接移除，重复提醒自动重排下一次；若进程/开机期间系统时区或时间被修改，需等下一次重排（开机/更新/精确闹钟权限变化）或重新保存提醒。
- 不需要新增依赖 / 权限 / Service / 资产；`MusicReminderReceiver` 为应用内广播接收器（`exported=false`），不导出、不受外部应用触发。
- 按约束未运行 Gradle 编译与打包；静态核对不能替代编译与真机验收。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R95.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R94.md -->

## CHANGELOG_v2.6_R94

# 清风工具箱 v2.6 — R94 播放方式（与其他应用一起播放 / 打断与恢复）

- 日期：2026-12-25
- 版本：2.6 / versionCode 26（不变）
- 工具中心：125 项（不变）
- 类型：参考 Voyage 1.1.5 `music_focus_*` 27 条中文文案语义，自有 Kotlin/Compose 实现；未复制 APK 代码或资源
- 验证状态：未编译 / 未打包（未运行 Gradle 编译 / 单测），未真机安装，未使用平台浏览器；仅静态测试与回归

## 新增文件

- `app/src/main/java/com/toolbox/allinone/media/MusicFocus.kt`（纯 Kotlin，无 Android import）：
  - `MusicFocusText`：`music_focus_*` 27 条中文文案逐字落地（24 条静态 + `RESUME_OTHERS_DESC` 1 条 `%1$d` 模板）；另补充「始终开启」「等待恢复时限」「确定」3 条自有面板文案。
  - `MusicFocusReaction`：`PAUSE` / `DUCK` / `IGNORE`（暂停 / 降低音量 / 照常播放）。
  - `MusicFocusMode`：`MIX` / `MIX_DUCK` / `DUCK_OTHERS` / `PAUSE_OTHERS`，由 `mixWithOthers` 与 `duckOthers` 组合得出。
  - `MusicFocusConfig`：默认 `mixWithOthers=false`、`duckOthers=false`、`onLoss=PAUSE`、`onDuck=DUCK`、`onTransient=PAUSE`、`duckLevelPercent=20`、`resumeAfterInterruption=true`、`resumeAfterOthers=false`、`resumeOthersWindowMinutes=5`、`pauseOnNoisy=true`；保持 R94 之前的焦点行为。
  - `MusicFocusRules`：`sanitize`（降低音量 5%–80%、等待时限 1–30 分钟）、`mode`、`summary`（4 种摘要）、`duckScale`、`duckPercentLabel`、`resumeWindowLabel`、`resumeOthersText`、`reactionLabel`、`reactionOptions`、`shouldPauseOnNoisy`、`shouldResumeAfterInterruption`、`shouldAutoResumeOthers`；预设 `DUCK_PRESETS = 10/20/30/50`、`RESUME_WINDOW_PRESETS = 1/3/5/10`，轮询间隔 `1_000 ms`。
  - `MusicFocusRuntime`：`@Volatile config` 进程内快照，`update` 自动 sanitize。
- `app/src/main/java/com/toolbox/allinone/media/MusicFocusController.kt`（Android 平台层）：
  - `MusicFocusCallbacks`（`onFocusPause` / `onFocusResume` / `onFocusDuck(scale)`）与 `MusicFocusController`。
  - 关闭 Media3 内置焦点处理（`setAudioAttributes(attrs, false)`）后统一使用 `AudioManager.requestAudioFocus(AudioFocusRequest)`：`PAUSE_OTHERS → AUDIOFOCUS_GAIN`，`DUCK_OTHERS / MIX_DUCK → AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`，`MIX → 不申请焦点`；`setWillPauseWhenDucked(false)` 让系统把提示音事件交给本控制器按 `onDuck` 设置处理。
  - 处理 `AUDIOFOCUS_LOSS`（其他应用开始播放）、`AUDIOFOCUS_LOSS_TRANSIENT`（短暂打断）、`AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK`（提示音）三类事件，分别执行暂停 / 降低音量 / 照常播放。
  - 通话保护：`AudioManager.mode` 为 `MODE_IN_CALL` / `MODE_IN_COMMUNICATION` / `MODE_RINGTONE` 时始终暂停，不受「照常播放」影响。
  - `AUDIOFOCUS_GAIN` 后按 `resumeAfterInterruption` 恢复短暂打断/通话暂停；永久丢失焦点且 `resumeAfterOthers=true` 时，在等待时限内每 1 秒轮询 `AudioManager.mode` 与 `isMusicActive`，其他应用停止后重新申请焦点并恢复。
  - `onUserPlay` / `onUserPause` / `onUserStop` / `onPlaybackEnded` / `refresh` / `setPlaying`；`onUserPlay` 返回 false 时调用方不得启动播放，焦点恢复后再由回调继续。
- `app/src/main/java/com/toolbox/allinone/media/MusicFocusSheet.kt`：
  - `MusicFocusStore`：本机 `qf_music_focus` 保存 10 个配置键（`mix_with_others`、`duck_others`、`on_loss`、`on_duck`、`on_transient`、`duck_level_percent`、`resume_after_interruption`、`resume_after_others`、`resume_others_window_minutes`、`pause_on_noisy`），读取时容错并 `sanitize`。
  - `saveAndApplyMusicFocusConfig`：保存后调用 `media.refreshMusicFocusPolicy()` 立即生效并返回新配置。
  - `MusicFocusSheet`：`ModalBottomSheet` 面板，包含播放方式两个开关与摘要卡、降低后的音量四档、三项打断响应（暂停 / 降低音量 / 照常播放）、通话时暂停（禁用开关 + 「始终开启」）、打断结束后继续、其他应用停止后继续与等待时限、耳机断开时暂停；每次改动立即保存并应用，底部「确定」关闭。

## 修改文件

- `app/src/main/java/com/toolbox/allinone/data/media/MediaPlaybackRepository.kt`：
  - `init` 读取 `MusicFocusStore.load` 写入 `MusicFocusRuntime`。
  - `exoPlayer` 改为 `setAudioAttributes(attrs, false)`，由 `MusicFocusController` 管理焦点；新增 `focusCallbacks` 与私有 `pauseForFocus()` / `resumeForFocus()` / `applyFocusDuck(scale)`。
  - `play()` 先 `focusController.onUserPlay()`，未获焦点时保持暂停并返回；`pause()` 调 `onUserPause()`；`stop()` / `release()` 调 `onUserStop()`；`onPlaybackStateChanged(STATE_ENDED)` 调 `onPlaybackEnded()`；`onIsPlayingChanged` 同步 `setPlaying`；网络恢复取链成功后同样先申请焦点再 `exoPlayer.play()`。
  - 新增 `refreshMusicFocusPolicy()` 与 `onAudioBecomingNoisy()`（按 `pauseOnNoisy` 决定暂停或继续）。
  - `applyFocusDuck` 在 `MusicSleepTimer.status.value.active` 时跳过音量写入，避免睡眠渐弱与焦点降低互相覆盖。
- `app/src/main/java/com/toolbox/allinone/domain/MediaRepository.kt`：新增 `refreshMusicFocusPolicy() {}` 与 `onAudioBecomingNoisy() { pause() }` 默认方法。
- `app/src/main/java/com/toolbox/allinone/media/MusicPlaybackService.kt`：耳机拔出/蓝牙断开接收器改调 `media().onAudioBecomingNoisy()`，由播放仓库按设置决定是否暂停。
- `app/src/main/java/com/toolbox/allinone/media/MusicMineScreen.kt`：「我的 → 偏好与维护」新增「播放方式」入口（与其他应用一起播放、打断与恢复），打开 `MusicFocusSheet`。
- `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt`、`ui/screens/OpenSourceScreen.kt`、`README.md`：新增 R94 公告（`v2_6_music_focus_r94_2026_12_25`）、开源参考分组与当前版本条目。

## 文案映射（Voyage 1.1.5 `music_focus_*`，27 条）

| 键 | 中文 | 使用位置 |
| --- | --- | --- |
| `music_focus_title` | 与其他应用一起播放 | 面板标题 |
| `music_focus_mode` | 播放方式 | 播放方式区标题 |
| `music_focus_mix` | 与其他应用一起播放 | 开关标题 |
| `music_focus_mix_desc` | 不打断其他应用的声音，两边同时播放 | 开关描述 |
| `music_focus_duck_others` | 降低其他应用的音量 | 开关标题 |
| `music_focus_duck_others_desc` | 播放时请系统调低其他应用的声音 | 开关描述 |
| `music_focus_summary_mix` | 与其他应用同时播放 | 播放方式摘要（混音） |
| `music_focus_summary_duck` | 其他应用播放时降低音量 | 播放方式摘要（降低其他应用） |
| `music_focus_summary_pause` | 其他应用播放时暂停 | 播放方式摘要（独占） |
| `music_focus_summary_mix_duck` | 同时播放，并降低其他应用的音量 | 播放方式摘要（混音 + 降低其他应用） |
| `music_focus_interruptions` | 打断与恢复 | 打断区标题 |
| `music_focus_others` | 其他应用发声时 | 打断区副标题 |
| `music_focus_on_loss` | 其他应用开始播放 | 第一项打断场景 |
| `music_focus_on_duck` | 提示音（通知、消息） | 第二项打断场景 |
| `music_focus_on_transient` | 短暂打断（导航播报、语音消息） | 第三项打断场景 |
| `music_focus_action_pause` | 暂停 | 打断响应选项 |
| `music_focus_action_duck` | 降低音量 | 打断响应选项 |
| `music_focus_action_ignore` | 照常播放 | 打断响应选项 |
| `music_focus_duck_level` | 降低后的音量 | 音量区标题（附当前百分比） |
| `music_focus_calls` | 通话时暂停 | 通话保护行标题 |
| `music_focus_calls_desc` | 来电响铃、电话与网络语音通话期间始终暂停 | 通话保护行描述 |
| `music_focus_resume` | 打断结束后继续 | 开关标题 |
| `music_focus_resume_desc` | 短暂打断或通话结束后自动继续播放 | 开关描述 |
| `music_focus_resume_others` | 其他应用停止后继续 | 开关标题 |
| `music_focus_resume_others_desc` | 因其他应用播放而暂停后，它在 %1$d 分钟内停止时继续播放 | 开关描述（按当前等待时限替换） |
| `music_focus_noisy` | 耳机断开时暂停 | 开关标题 |
| `music_focus_noisy_desc` | 拔出有线耳机或蓝牙断开时暂停，避免外放 | 开关描述 |

模板在 Kotlin 中写 `%1\$d`；`MusicFocusRules.resumeOthersText(minutes)` 把它替换为规范化后的分钟数。

## 行为与边界

- 默认配置保持旧行为：请求独占焦点（`AUDIOFOCUS_GAIN`）、短暂打断/提示音时按旧逻辑暂停/降低音量（20%）、打断后恢复、其他应用停止不自动恢复、耳机断开暂停；配置存本机 `qf_music_focus`，不新增权限/Service/依赖/资产/路由。
- 播放方式对应关系：
  - `mixWithOthers=false, duckOthers=false` → 摘要「其他应用播放时暂停」，申请 `AUDIOFOCUS_GAIN`；
  - `mixWithOthers=false, duckOthers=true` → 摘要「其他应用播放时降低音量」，申请 `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`；
  - `mixWithOthers=true, duckOthers=false` → 摘要「与其他应用同时播放」，不申请焦点；
  - `mixWithOthers=true, duckOthers=true` → 摘要「同时播放，并降低其他应用的音量」，申请 `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`（申请失败仍允许混音播放）。
- 打断响应：`PAUSE` 暂停并等待/轮询恢复；`DUCK` 将播放器音量降到 `duckLevelPercent%`，焦点恢复或重新播放时恢复 1f；`IGNORE` 保持当前音量继续播放。通话/响铃期间始终暂停，`onDuck/onTransient` 的「照常播放」不覆盖通话保护。
- 「打断结束后继续」作用于 `LOSS_TRANSIENT` 与通话暂停；关闭后收到 `AUDIOFOCUS_GAIN` 仍保持暂停，需用户手动继续。「其他应用停止后继续」作用于 `AUDIOFOCUS_LOSS` 且 `onLoss=PAUSE`：在等待时限内每秒检查 `AudioManager.mode == MODE_NORMAL` 且 `isMusicActive == false`，满足后重新申请焦点并恢复；超时不再恢复，需用户手动继续。
- 通话判定依赖系统 `AudioManager.mode` 的 `MODE_IN_CALL / MODE_IN_COMMUNICATION / MODE_RINGTONE`；若设备/OEM 不设置该 mode，则回落到「短暂打断」设置（默认暂停）。
- 睡眠渐弱期间（`MusicSleepTimer.status.value.active`）不叠加焦点降低音量，暂停/照常播放仍生效，避免两个流程同时写 `player.volume` 互相覆盖。
- 设置保存后对正在出声的播放立即重算焦点请求；缓冲中或已暂停时在下次开始/恢复时应用；修改设置本身不会自动恢复已被打断暂停的播放。
- 焦点暂停不清空队列、不重置播放进度，网络恢复取链成功后也先申请焦点再开始播放；队列自然播完释放焦点。
- `AudioManager.isMusicActive` 只能判断“是否有音乐播放中”，对非音乐用途（通话/提示音）依赖 `mode` 与系统焦点事件；不同厂商焦点策略可能存在差异。
- 未新增工具（125 项）、未新增依赖/权限/Service/资产，未修改 Manifest / Gradle / 路由 / Room schema；版本保持 2.6 / 26；未复制 APK 内代码或资源。

## 验证与风险

- `tools/test_round324_music_focus.py`：27 条文案逐字、Python 镜像规则（默认值、sanitize、4 种 mode/summary、降低音量比例、等待时限与恢复判定、摘要与标签）、模型/控制器/面板/仓库/服务/我的页契约、文档/公告/开源/README/版本/工具数/Manifest/Gradle、括号配平与长程节点检查。
- 回归：`test_round323_music_cache.py`、`test_round322_music_queue_panel.py`、`test_round321_music_playlists.py`、`test_round320_music_queues.py`、`test_round319_music_sleep.py`、`test_round318_music_report.py`。
- 编译风险：`AudioFocusRequest.Builder.setOnAudioFocusChangeListener(listener, handler)`、`requestAudioFocus(AudioFocusRequest)`、`abandonAudioFocusRequest`、`AudioManager.mode` / `isMusicActive` 与 `setAudioAttributes(attrs, false)` 为 Android API 26+/Media3 公开 API，按文档静态核对，尚未经 Gradle 编译验证，需授权后实测。
- 真机风险：系统是否把来电/通话/响铃映射到 `AudioManager.mode`、各 OEM 对 `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` 与 `isMusicActive` 的实现差异、轮询恢复的延迟（最多约 1 秒）均需真机验证。
- 长程：`lh validate`、`长任务门禁.py --can-stop --json`、`校验索引.py`；详见 `reports/ROUND324_R94_VOYAGE_MUSIC_FOCUS_20261225.md`。

## 文档

- 本文件：`CHANGELOG_v2.6_R94.md`；开发报告：`reports/ROUND324_R94_VOYAGE_MUSIC_FOCUS_20261225.md`；经验：`qingfeng-toolbox-r94-music-focus.md`。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R94.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R93.md -->

## CHANGELOG_v2.6_R93

# 清风工具箱 v2.6 — R93 音乐缓存设置（边听边缓存 / 动态上限 / 无上限与清理）

- 日期：2026-12-25
- 版本：2.6 / versionCode 26（不变）
- 工具中心：125 项（不变）
- 类型：参考 Voyage 1.1.5 `music_cache_*` 13 条中文文案语义，自有 Kotlin/Compose 实现；未复制 APK 代码或资源
- 验证状态：未编译 / 未打包（未运行 Gradle 编译 / 单测），未真机安装，未使用平台浏览器；仅静态测试与回归

## 新增文件

- `app/src/main/java/com/toolbox/allinone/media/MusicCache.kt`（纯 Kotlin，仅 `java.util.Locale` 与 `kotlin.math.roundToInt`）：
  - `MusicCacheText`：`music_cache_*` 13 条中文文案（9 条静态 + `range` / `reserve` / `tooLarge` / `tooSmall` 四个模板）；另补充标题、当前占用、自定义弹窗、清除确认、关闭开关提示等自有文案。
  - `MusicCacheConfig(enabled = true, limitBytes = 512 MB)`：默认保持旧行为。
  - `MusicCacheRules`：`MIN_BYTES = 64 MB`、`MAX_BYTES = 2 GB`、`DEFAULT_BYTES = 512 MB`、`RESERVE_BYTES = 512 MB`、`PRESETS_BYTES = 128 MB / 256 MB / 512 MB / 1 GB`；`normalizeLimitBytes`（脏值回落默认、`<= 0` 表示无上限）、`formatBytes`、`parseMegabytes`、`validateMegabytes`、`errorMessage`、`rangeText`、`reserveText`、`effectiveLimitBytes`（无上限时按 `currentCacheBytes + usableSpaceBytes - 512 MB` 计算实际驱逐上限）。
  - `MusicCacheRuntime`：`@Volatile enabled/limitBytes` 运行时配置快照。
- `app/src/main/java/com/toolbox/allinone/media/MusicCacheEvictor.kt`：
  - `DynamicMusicCacheEvictor(maxBytesProvider: (currentCacheBytes: Long) -> Long)` 实现 Media3 1.5.1 `CacheEvictor`。
  - `requiresCacheSpanTouches() = true`；`onStartFile` 按写入长度预驱逐，`onSpanAdded` / `onSpanTouched` 维护按 `lastTouchTimestamp` 排序的 `TreeSet<CacheSpan>` 并在超限时 `cache.removeSpan`；`maxBytesProvider` 每次实时读取，不释放/重建 `SimpleCache`。回调在 SimpleCache 缓存锁内触发，内部不再额外加锁避免跨锁死锁。
- `app/src/main/java/com/toolbox/allinone/media/MusicCacheSheet.kt`：
  - `MusicCacheStore`：本机 `qf_music_cache` 保存 `enabled` 与 `limit_bytes`。
  - `saveAndApplyMusicCacheConfig`：保存后调用 `media.refreshMusicCachePolicy()` 立即应用并返回新配置。
  - `MusicCacheSheet`：`ModalBottomSheet` 面板，包含「边听边缓存」开关与描述、缓存上限 2 列选项（128 MB / 256 MB / 512 MB / 1 GB / 无上限 / 自定义）、范围与系统保留空间说明、自定义 MB 弹窗（空/非整数/过小/过大提示）、当前音频缓存占用（0 显示「暂无缓存」）、清除缓存二次确认与「缓存已清除」提示。

## 修改文件

- `app/src/main/java/com/toolbox/allinone/data/media/MediaPlaybackRepository.kt`：
  - 移除固定 `LeastRecentlyUsedCacheEvictor(512 MB)`，改用 `DynamicMusicCacheEvictor`；`init` 读取 `MusicCacheStore.load` 写入 `MusicCacheRuntime`。
  - 数据源改为 `CacheDataSource.Factory` + `DefaultDataSource.Factory` 上游工厂 + `DataSource.Factory` 开关门控：`MusicCacheRuntime.enabled` 为 true 走缓存读写，关闭时直接走上游，下次创建数据源生效。
  - `refreshMusicCachePolicy()`：重新读取配置，固定上限时按 `musicCache.keys` 逐个 `removeResource` 直到 `cacheSpace <= limit`；无上限不主动裁剪。
- `app/src/main/java/com/toolbox/allinone/domain/MediaRepository.kt`：新增 `refreshMusicCachePolicy(): Long = musicCacheSizeBytes()` 默认方法。
- `app/src/main/java/com/toolbox/allinone/media/MusicMineScreen.kt`：
  - 「我的 → 偏好与维护」新增「缓存设置」入口，打开 `MusicCacheSheet`。
  - 原有「清除缓存」先调用 `container.media.clearMusicCache()` 安全移除音频缓存，再递归删除其余临时缓存并跳过 `music_cache` 目录，避免绕过 SimpleCache 索引直接删文件。
- `app/src/main/java/com/toolbox/allinone/media/MusicApiSettingsSheet.kt`：缓存区注释更新为「R93 起上限可在缓存设置动态调整，默认 512MB」。
- `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt`、`ui/screens/OpenSourceScreen.kt`、`README.md`：新增 R93 公告、开源参考分组与当前版本条目。

## 文案映射（Voyage 1.1.5 `music_cache_*`，13 条）

| 键 | 中文 | 使用位置 |
| --- | --- | --- |
| `music_cache_clear` | 清除缓存 | 当前占用卡片右侧按钮 |
| `music_cache_cleared` | 缓存已清除 | 确认清除后的提示 |
| `music_cache_confirm` | 确定 | 清除确认主按钮与面板底部关闭按钮 |
| `music_cache_custom` | 自定义 | 上限网格自定义项 |
| `music_cache_empty` | 暂无缓存 | 当前占用为 0 时显示 |
| `music_cache_limit` | 缓存上限 | 上限区标题 |
| `music_cache_range` | 可设 %1$s 至 %2$s | 上限说明与自定义弹窗提示（64 MB 至 2 GB） |
| `music_cache_reserve` | 不设上限时仍为系统保留 %1$s 可用空间 | 上限说明与自定义弹窗提示（512 MB） |
| `music_cache_toggle` | 边听边缓存 | 开关标题 |
| `music_cache_toggle_desc` | 缓存已播放的歌曲、歌词与封面 | 开关描述 |
| `music_cache_too_large` | 不能大于 %1$s | 自定义校验过大提示（不能大于 2 GB） |
| `music_cache_too_small` | 不能小于 %1$s | 自定义校验过小提示（不能小于 64 MB） |
| `music_cache_unlimited` | 无上限 | 上限网格无上限项 |

模板占位符在 Kotlin 中写 `%1\$s`，通过 `String.format(Locale.ROOT, ...)` 输出与原文一致。

## 行为与边界

- 默认配置：开启 + 512 MB（与 R93 前固定行为一致）；配置存本机 `qf_music_cache`，不新增权限/Service/依赖/资产/路由。
- 固定上限：`DynamicMusicCacheEvictor` 实时读取上限，后续缓存写入按 LRU 驱逐；把上限从较高值调低时，`refreshMusicCachePolicy()` 立即按 key 移除已有缓存直到不超限。
- 无上限：驱逐器按 `当前缓存 + 可用空间 - 512 MB` 计算实际上限，保留 512 MB 系统可用空间；该计算只在无上限模式且触发驱逐时查询 `cacheDir.usableSpace`。
- 自定义上限：只接受正整数 MB，范围 64–2048 MB；空/非数字提示「请输入整数（MB）」，过小/过大分别使用原文案；保存成功提示「上限已保存」。
- 关闭「边听边缓存」：不删除已有缓存，只是后续新建数据源直接走上游；正在播放曲目已建立的缓存数据源可能继续到重新建链为止。重新开启后恢复走缓存。
- 清除缓存：二次确认后调用既有 `clearMusicCache()`（按 key 安全移除，可在播放中执行），不影响收藏、歌单、下载文件与播放队列；原「清除缓存」临时缓存入口改为先清音频缓存并跳过 `music_cache` 目录。
- 文案边界：参考文案「缓存已播放的歌曲、歌词与封面」逐字保留；实际开关与上限只控制音频流缓存（`CacheDataSource`），歌词与封面缓存仍由既有 `MusicLyricsCache` / 封面加载机制管理，不随「缓存设置」改变。清除音频缓存也不会清空歌词/封面缓存。
- 播放器缓存实例不重建：避免 R92 决策中提到的播放中释放/删除缓存目录导致读端异常或半截数据的风险。
- 未新增工具（125 项）、未新增依赖/权限/Service/资产，未修改 Manifest / Gradle / 路由 / Room schema；版本保持 2.6 / 26；未复制 APK 内代码或资源。

## 验证与风险

- `tools/test_round323_music_cache.py`：13 条文案逐字、Python 镜像规则（上限归一、MB 校验、字节格式化、无上限空间公式、配置默认值）、模型/驱逐器/面板/仓库/我的页契约、文档/公告/开源/README/版本/工具数/Manifest/Gradle、括号配平与长程节点检查。
- 回归：`test_round322_music_queue_panel.py`、`test_round321_music_playlists.py`、`test_round320_music_queues.py`、`test_round319_music_sleep.py`、`test_round318_music_report.py`。
- 编译风险：`DynamicMusicCacheEvictor` 依据本机 Media3 1.5.1 `media3-datasource-1.5.1.aar` 常量池核对 `CacheEvictor` / `CacheSpan` / `Cache` 方法签名；`DataSource.Factory` SAM 转换、`CacheSpan.lastTouchTimestamp/length` 字段与 `requiresCacheSpanTouches()` 的 Kotlin 覆写尚未经 Gradle 编译验证，需授权后实测。
- 长程：`lh validate`、`长任务门禁.py --can-stop --json`、`校验索引.py`；详见 `reports/ROUND323_R93_VOYAGE_MUSIC_CACHE_20261225.md`。
## 文档

- 本文件：`CHANGELOG_v2.6_R93.md`；开发报告：`reports/ROUND323_R93_VOYAGE_MUSIC_CACHE_20261225.md`；经验：`qingfeng-toolbox-r93-music-cache.md`。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R93.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R92.md -->

## CHANGELOG_v2.6_R92

# 清风工具箱 v2.6 — R92 播放队列面板（查找 / 分组 / 上限 / 收藏存歌单）

- 日期：2026-12-25
- 版本：2.6 / versionCode 26（不变）
- 工具中心：125 项（不变）
- 类型：参考 Voyage 1.1.5 `music_queue_*` 18 条中文文案语义，自有 Kotlin/Compose 实现；未复制 APK 代码或资源
- 验证状态：未编译 / 未打包（未运行 Gradle 编译 / 单测），未真机安装，未使用平台浏览器；仅静态测试与回归

## 新增文件

- `app/src/main/java/com/toolbox/allinone/media/MusicQueuePanel.kt`（192 行，纯 Kotlin，仅 `java.util.Locale` 与 `kotlinx.coroutines.flow`）：
  - `MusicQueueText`：`music_queue_*` 18 条中文文案（含 `limitReached(limit)` 模板，Kotlin 写 `%1\$d`）；补充侧栏自有文案。
  - `QueueBucket`（PLAYED / NOW / NEXT / OTHERS）、`QueueEntry`、`QueueGroups`、`LimitedQueue`。
  - `MusicQueueRules`：可选上限 `0/50/100/200/500`、`normalizeLimit`、`appendCapacity`、`canSelectLimit`、`limitQueue`（保留当前起始曲的窗口裁剪）、`matches`、`entries`（分组 + 查找）、`locateRow`、`clampPanelWidth`、`defaultPanelWidthDp`。
  - `MusicQueueFillStatus`：`reset` / `finish(attempted, resolvedAny)`，仅在仍有候选歌曲但整轮未解析出任何链接时置失败。
- `app/src/main/java/com/toolbox/allinone/media/MusicQueuePanelSheet.kt`（691 行）：
  - `MusicQueueLimitStore`：本机 `qf_music_queue_panel` 保存队列上限与侧栏宽度。
  - `favoriteQueueSongs`：本地/直链写入 `qf_media` 本机收藏标记，能反查在线歌曲 ID 的条目同步写入在线收藏列表；仅本机读写，不发起网络请求。
  - `MusicQueuePanelSheet`：右侧可调宽侧栏（左侧 18dp 分隔条左右拖动，宽度按屏幕钳制并记住）；标题/关闭、清空队列（二次确认）、定位到当前播放、队列内查找、队列上限选择与达到上限提示、分组列表、长按拖动排序与上下箭头微调、3 秒撤销移除、全部收藏、存为自建歌单（默认名「歌单 N」、空名/重名提示）、播放列表入口。

## 修改文件

- `app/src/main/java/com/toolbox/allinone/media/MediaPlayerScreen.kt`（4125 行）：队列面板调用改为 `MusicQueuePanelSheet`，删除旧内联 `QueueSheet`。
- `app/src/main/java/com/toolbox/allinone/data/media/MediaPlaybackRepository.kt`（1105 行）：`setQueue` 按本机上限裁剪并保留当前起始曲、重置补链失败状态；`appendQueue` 按剩余容量截断追加。
- `app/src/main/java/com/toolbox/allinone/media/MusicQueuePrefetcher.kt`（141 行）：按队列上限规划与截断补链批次；记录本轮是否尝试/是否解析到链接，结束后更新 `MusicQueueFillStatus`。
- `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt`：新增 `ANNOUNCEMENT_BODY_2026_12_25_R92` 与置顶公告 `v2_6_music_queue_panel_r92_2026_12_25`。
- `app/src/main/java/com/toolbox/allinone/ui/screens/OpenSourceScreen.kt`：置顶 R92 开源参考分组。
- `README.md`：当前版本标题改为 R92 持续增强，新增 R92 条目与文档链接。

## 文案映射（Voyage 1.1.5 `music_queue_*`，18 条）

| 键 | 中文 | 使用位置 |
| --- | --- | --- |
| `music_queue_clear` | 清空队列 | 侧栏按钮与清空确认主按钮 |
| `music_queue_divider` | 拖动调整队列宽度 | 左侧分隔条语义描述 |
| `music_queue_empty` | 播放队列为空 | 队列空态标题与计数行 |
| `music_queue_fill_failed` | 歌单其余歌曲载入失败 | 补链状态提示 |
| `music_queue_filter` | 在队列中查找 | 搜索框占位 |
| `music_queue_full` | 播放队列已满 | 达到上限时的计数行标记 |
| `music_queue_limit` | 播放队列上限 | 上限选择区标题 |
| `music_queue_limit_reached` | 播放队列已达上限 %1$d 首 | 达到上限说明与选择过小上限提示 |
| `music_queue_limit_unlimited` | 不限 | 上限 0 选项 |
| `music_queue_locate` | 定位到当前播放 | 定位按钮，清空查找并滚动到当前曲 |
| `music_queue_next` | 接下来播放 | 紧邻当前曲的下一首分组标题 |
| `music_queue_now` | 正在播放 | 当前曲分组标题 |
| `music_queue_others` | 队列中的其他歌曲 | 后续其余歌曲/无有效当前曲分组标题 |
| `music_queue_played` | 已播放 | 当前曲之前的歌曲分组标题 |
| `music_queue_remove` | 移出队列 | 移除图标语义 |
| `music_queue_reorder` | 拖动排序 | 拖动手柄语义 |
| `music_queue_save` | 全部收藏 | 侧栏底部按钮 |
| `music_queue_save_playlist` | 存为歌单 | 侧栏底部按钮与弹窗标题 |

模板占位符在 Kotlin 中写 `%1\$d`，通过 `String.format(Locale.ROOT, ...)` 输出与原文一致。

## 行为与边界

- 上限：新建队列超限时切出包含起始曲的窗口；追加/后台补链只保留剩余容量；播放中不允许把上限调到小于当前队列长度（提示已达上限），避免静默裁掉正在播放的队列。
- 搜索与排序：查找状态下仅展示命中条目并禁用拖拽/箭头排序（避免分组下标歧义）；清空查找后可用长按拖动或上下箭头微调；移出仍延迟 3 秒并可撤销。
- 分组：已播放为当前曲之前，正在播放为当前曲，接下来播放为紧邻下一首，队列中的其他歌曲为其后剩余曲目；无有效当前曲时全部归入其他歌曲。
- 收藏与存歌单：全部收藏只写本机偏好与已有本地/在线收藏模型，不联网；存歌单调用本地歌单仓库并检查空名/重名，不新增存储键。
- 侧栏宽度：保存整数 dp 到本机偏好；宽度限制为 `min(340dp, 屏宽-18dp)` 到 `屏宽-18dp`，留出 18dp 拖动手柄。
- 未新增工具（125 项）、未新增依赖/权限/Service/资产，未修改 Manifest / Gradle / 路由 / Room schema；版本保持 2.6 / 26；未复制 APK 内代码或资源。

## 静态验证

- `tools/test_round322_music_queue_panel.py`：18 条文案逐字、Python 镜像分组/查找/上限裁剪/宽度限制/补链失败、源码契约、公告/开源/README/版本/工具数/Manifest/Gradle、括号配平与长程节点检查。
- 回归：`test_round321_music_playlists.py`、`test_round320_music_queues.py`、`test_round319_music_sleep.py`、`test_round318_music_report.py`。
- 长程：`lh validate`、`长任务门禁.py --can-stop --json`、`校验索引.py`；详见 `reports/ROUND322_R92_VOYAGE_MUSIC_QUEUE_PANEL_20261225.md`。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R92.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R91.md -->

## CHANGELOG_v2.6_R91

# CHANGELOG · 清风工具箱 v2.6 R91（歌单管理 / 编辑整理与批量选歌）

日期：2026-12-25
版本：保持 v2.6 / `versionCode 26`（不升版本号）
参考：Voyage 官方 1.1.5 解包中文资源 `music_playlist_*`（37 条，`res/values-b+zh+Hans/strings.xml` 第 7313–7349 行）

> 按用户长期约束：本轮**未运行 Gradle 编译 / 测试 / 打包（未编译、未打包）**，未使用平台浏览器，未复制 Voyage APK 内代码或资源，未调用任何 Voyage 在线接口；纯本地功能、不联网；未新增工具（工具中心仍 125 项），未新增依赖 / 权限 / Service / 资产；**静态核对不能替代编译与真机验收**。

## 新增 / 修改

- 新增 `app/src/main/java/com/toolbox/allinone/media/MusicPlaylist.kt`（纯 Kotlin，仅 `java.util.Locale`）
  - `MusicPlaylistText`：逐条落地 `music_playlist_*` 37 条中文文案（全部添加到歌单 / 添加到歌单失败，请重试 / 所选歌曲信息不完整，无法加入歌单 / 歌单不存在或已被删除 / 所选歌曲已在歌单中 / 未选择歌曲 / 添加歌曲 / 添加到歌单 / 已添加 %1$d 首到「%2$s」/ 已添加 / 另存为自建歌单 / 封面 / 跟随歌曲 / 新建歌单 / 以所选歌曲创建 / 已创建「%1$s」/ 自建歌单 / 暂无自建歌单 / 自定义顺序 / 歌单 %1$d / 简介（选填）/ 放弃 / 保存更改？/ 编辑歌单 / 整理歌曲 / 歌单名称 / 选择歌单 / 勾选要加入的歌曲 / 已在歌单 / 从歌单移除 / 已移除 %1$d 首 / 保存 / 歌单已保存 / 倒序 / 此处暂无歌曲 / 本地歌曲 / 选中的歌曲），模板占位符 `$` 在 Kotlin 字符串中统一用 `\$` 转义，提供 `added` / `created` / `defaultName` / `removed` 格式化函数。
  - 模型：`MusicPlaylistDraft(playlistId, name, description, coverUri, songUris)`；`PlaylistAddStatus`（ADDED / NONE_SELECTED / ALL_PRESENT / INVALID / MISSING / FAILED）与 `PlaylistAddOutcome(status, addedCount, message)`。
  - `MusicPlaylistRules` 纯规则：`isUsableSongUri`（仅 content:// / file:// / http:// / https://）、`sanitizeIncoming`（trim + 过滤无效 + 去重保序）、`defaultName`（从 1 找首个未占用「歌单 N」，扫描上限 9999）、`draftOf`、`normalizedName`、`isEditDirty`（名称/简介/封面 trim 比较，忽略首尾空白）、`isCreateDirty`（对比初始默认名，输入简介或封面也算更改）、`addSongs` / `removeSongs`、`reorder`（越界/同位 no-op）、`reverse`、`resolveAddOutcome`（未选择 → 未选择歌曲；歌单缺失 → 歌单不存在或已被删除；无效 URI → 所选歌曲信息不完整；全部已存在 → 所选歌曲已在歌单中；成功 → 已添加 N 首到「名称」）、`failedOutcome`（添加到歌单失败，请重试）。
- 修改 `app/src/main/java/com/toolbox/allinone/media/LocalPlaylistRepository.kt`（向后兼容旧记录）
  - `LocalPlaylist` 新增 `description: String = ""`、`coverUri: String = ""`、`updatedAt: Long = createdAt`，旧记录缺字段自动回落默认值，原 `name / createdAt / songs` 保持不变。
  - `create(name, description = "", coverUri = "", songs = emptyList())` 仍兼容旧 `create(name)`；`update(id, name, description, coverUri)` 名称为空保留原名；`rename` 更新 `updatedAt`。
  - 新增 `addSongs(id, uris): Int?`（歌单不存在返回 null，否则返回实际新增数，内部走 `MusicPlaylistRules.addSongs`）、`removeSongs(id, uris): Int?`、`replaceSongs`、`moveSong`、`reverseSongs`、`copy(id, newName = "")`（名称留空自动用「歌单 N」）。
  - `encode` 增量写入 `description` / `coverUri` / `updatedAt`；`decode` 用 `optString` / `optLong` 读取并回落；SharedPreferences 仍为 `local_playlists` / 前缀 `playlist_`。
- 新增 `app/src/main/java/com/toolbox/allinone/media/MusicPlaylistEditorSheet.kt`（Compose `ModalBottomSheet`，复用 `QfPopupDefaults.sheetShape`）
  - 新建/编辑歌单弹层：标题、歌单名称 `OutlinedTextField`、简介（选填）多行输入、封面预览与选择（`ActivityResultContracts.OpenDocument` 选本地图片，尝试 `takePersistableUriPermission` 保留读取授权；「跟随歌曲」清空自定义封面）。
  - 未保存更改关闭确认：`isEditDirty` / `isCreateDirty` 检测更改，弹出「保存更改？」提供「保存 / 放弃」，避免误丢草稿；保存按钮在名称全空（新建或编辑回退原名后仍空）时禁用。
- 新增 `app/src/main/java/com/toolbox/allinone/media/MusicPlaylistSongPickerSheet.kt`（Compose 两个弹层）
  - `MusicPlaylistTargetPickerSheet`：「选择歌单」弹层列出本机自建歌单（封面、名称、歌曲数、简介），空列表显示「暂无自建歌单」，选中返回目标歌单。
  - `MusicPlaylistSongPickerSheet`：「勾选要加入的歌曲」弹层通过 `scanAudioLibrary(context)` 读取本地歌曲（`runCatching` 容错），显示「本地歌曲」/「选中的歌曲」计数、复选框多选；已在目标歌单的歌曲显示「已在歌单」并禁用勾选；未选择提示「未选择歌曲」，无效选择提示「所选歌曲信息不完整，无法加入歌单」；主按钮文案由调用方传入「全部添加到歌单」或「以所选歌曲创建」。
- 修改 `app/src/main/java/com/toolbox/allinone/media/PlaylistScreen.kt`
  - 新增 `internal fun addSongsToPlaylist`：统一执行歌单存在性检查、`resolveAddOutcome` 预判与 `repo.addSongs` 写入，结果映射为已添加 / 已在歌单 / 歌单缺失 / 未选择 / 无效 / 失败提示。
  - 歌单列表 `PlaylistListScreen`：统一改用 `MusicPlaylistEditorSheet` 新建/编辑（新建默认名「歌单 N」，重名拦截）；分区标题改为「自建歌单」、空态「暂无自建歌单」；新增「全部添加到歌单」（先选目标歌单再勾选本地歌曲批量添加）与「以所选歌曲创建」（直接勾选本地歌曲创建新歌单并提示「已创建」）；卡片显示简介与自定义封面。
  - 歌单详情 `PlaylistDetailScreen`：头部显示封面、歌曲数、「自建歌单」与简介；操作行提供「添加歌曲」「整理歌曲 / 完成」「另存为自建歌单」；整理模式支持勾选歌曲、上移 / 下移调整「自定义顺序」、「倒序」、底部「从歌单移除（N）」批量移除并提示已移除数量；单曲删除、编辑歌单（名称/简介/封面）、未保存确认与删除歌单确认保留。
  - `AddToPlaylistSheet` 单曲加入弹层：已在目标歌单的行显示「已添加」标记；其余兼容旧流程。
  - 提示条统一使用 `MaterialTheme.colorScheme.primary`。
- 修改 `app/src/main/java/com/toolbox/allinone/media/MusicVoyageComponents.kt`：`MusicVoyagePlaylistCard` 新增可选 `description` / `coverUri` 参数（默认空，兼容旧调用）；有自定义封面时用 `SongCoverImage` 展示，有简介时副标题显示「N 首 · 简介」。
- 修改 `core/AppVersion.kt`：新增 `ANNOUNCEMENT_BODY_2026_12_25_R91` 与公告 `v2_6_music_playlists_r91_2026_12_25`，置顶于 R90 之前。
- 修改 `ui/screens/OpenSourceScreen.kt`：置顶「R91 Voyage 1.1.5 歌单管理（编辑 / 整理 / 批量选歌）」分组，说明 `music_playlist_*` 37 条、新增/升级文件、不联网、不新增权限/Service/依赖。
- 修改 `README.md`：标题更新为 R91，新增 R91 条目（位于 R90 前），详细变更列表补 `CHANGELOG_v2.6_R91.md`。
- 修改 `tools/test_round320_music_queues.py`：README 版本标题断言放宽为 `R(?:9\d|1\d{2,})`，loop-state `task_id` 断言放宽为 R90 或后续 R9x（不改变 R90 节点与完成检查）。
- 新增 `tools/test_round321_music_playlists.py`：Voyage `music_playlist_*` 37 条逐字比对、Python 镜像纯函数（URI 校验/清洗/默认名/脏检查/增删/重排/倒序/添加结果状态与文案）、仓库与界面契约、公告/开源/README/Manifest/Gradle/工具数 125/版本 2.6/26/Kotlin 括号配平、R90 测试兼容与 `.long-horizon` 节点。

## 限制与未完成

- 未运行 Gradle 编译 / 测试 / 打包，未真机 / 模拟器验证；Kotlin / Compose 类型、`OpenDocument` 持久读授权、`ModalBottomSheet` 与长列表滚动、`SongCoverImage` 对 `content://` 自定义封面的加载均为静态核对，不能替代编译与真机验收。
- 歌单排序采用「上移 / 下移」按钮与「倒序」，未实现触摸拖拽排序；新建歌单由默认「歌单 N」起名再进入编辑修改；列表新建时拦截重名，编辑改名未做重名校验。
- 「添加歌曲」与「以所选歌曲创建」的候选来源仅为本机 MediaStore 扫描到的本地歌曲，不做在线歌单导入、不联网、不抓取平台链接；「全部添加到歌单」需先在「选择歌单」弹层指定目标。
- 自定义封面通过系统文件选择器获取本地图片 URI 并在本机保存；旧版本地歌单 JSON 无损读取，但旧版备份若未携带新增字段将回落空简介/默认封面。自定义封面 URI 属于设备本地授权，不保证跨设备恢复后仍可读取。
- 歌单列表 / 详情只更新本机 `local_playlists` 数据，与播放页 R90「播放列表（多播放队列）」为两套独立功能（前者是本地歌单库，后者是当前播放队列的多套列表）。
- 文案全部为自有 Kotlin/Compose 实现与自有中文常量，未复制 APK 代码或资源；新增 Kotlin 文件未出现参考品牌名（`PlaylistScreen.kt` 沿用工程既有组件名）。
- 静态核对不能替代编译与真机验收。

## 校验

- `python3 tools/test_round321_music_playlists.py`
- `python3 tools/test_round320_music_queues.py`（README 标题与 loop-state task_id 断言已放宽为 R91+）
- `python3 tools/test_round319_music_sleep.py`
- `python3 tools/test_round318_music_report.py`
- 详情报告：`reports/ROUND321_R91_VOYAGE_MUSIC_PLAYLISTS_20261225.md`

<!-- CHANGELOG_END:CHANGELOG_v2.6_R91.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R90.md -->

## CHANGELOG_v2.6_R90

# CHANGELOG · 清风工具箱 v2.6 R90（播放列表 / 多播放队列管理）

日期：2026-12-25
版本：保持 v2.6 / `versionCode 26`（不升版本号）
参考：Voyage 官方 1.1.5 解包中文资源 `music_queues_*`（21 条，`res/values-b+zh+Hans/strings.xml` 第 7454–7474 行）

> 按用户长期约束：本轮**未运行 Gradle 编译 / 测试 / 打包（未编译、未打包）**，未使用平台浏览器，未复制 Voyage APK 内代码或资源，未调用任何 Voyage 在线接口；未新增工具（工具中心仍 125 项），未新增依赖 / 权限 / Service / 资产；**静态核对不能替代编译与真机验收**。

## 新增 / 修改

- 新增 `app/src/main/java/com/toolbox/allinone/media/MusicQueues.kt`（207 行，纯 Kotlin，仅 `java.util.Locale`）
  - `MusicQueuesText`：逐条落地 `music_queues_*` 21 条中文文案（全部播放列表 / 已新建 / 默认播放列表 / 删除播放列表 / 正在使用 / 删除确认 / 已删除 / 最多 N 个播放列表 / 至少保留一个播放列表 / 管理 / 播放列表名称 / 新建 / 新建空白列表 / 复制当前列表 / 自动编号 / 在新播放列表中播放 / 重命名 / 切换到此列表 / 已切换 / 播放列表），模板占位符 `$` 在 Kotlin 字符串中统一用 `\$` 转义，提供 `created` / `deleteTitle` / `full` / `numbered` / `switched` 格式化函数；另有自有补充文案（已重命名 / 完成 / 取消 / 保存 / 关闭 / 删除后不可恢复。 / 当前列表为空）。
  - 模型：`MusicQueueProfile(id, name, songs, currentIndex, updatedAt)`；`MusicQueuesState(activeId, queues)` 含 `active` 与 `queue(id)`。
  - `MusicQueues` 纯逻辑：`DEFAULT_ID = "default"`、`MAX_QUEUES = 10`；`defaultState`（从当前播放器队列建默认列表）、`sanitize`（去重 id / 截断 10 / 去掉空 URI / 夹紧索引 / 空名称回填 / 至少保留一个默认列表 / activeId 回退）、`nextQueueNumber`（从列表数 + 1 找未占用「播放列表 N」）、`addBlank`、`addCopy`、`rename`（去空白、空名称无效）、`switchTo`、`delete`（删除当前列表按原位置顺延，末尾删除回到第一个；只剩一个时拒绝）、`syncActive`（同步当前列表歌曲与当前索引，**空队列直接返回不覆盖已保存列表**）。
- 新增 `app/src/main/java/com/toolbox/allinone/media/MusicQueueStore.kt`（104 行）
  - 本机 SharedPreferences `qf_music_queues_v1` / 键 `state_json`；`newId()` 生成 `q_` + UUID 前 12 位。
  - `load(context, fallbackSongs, fallbackIndex, now)`：优先解码已有 JSON 并 `sanitize`，否则用当前播放器队列建默认列表；`save` 先 `sanitize` 再写；`encode` 写 `version = 1`、`activeId`、`queues[]` 与每首歌完整字段（uri/title/artist/album/durationMs/coverUrl/playbackSource/playbackQuality）；`decode` 用 `runCatching` 容错，损坏返回 null。
- 新增 `app/src/main/java/com/toolbox/allinone/media/MusicQueuesSheet.kt`（336 行，Compose `ModalBottomSheet`，复用 `QfPopupDefaults.sheetShape`）
  - 顶部「播放列表」标题 +「管理 / 完成」+「新建」切换；统计行「全部播放列表 · N/10」，达到上限显示「最多 10 个播放列表」。
  - 新建区：「新建空白列表」「复制当前列表」「在新播放列表中播放」（当前列表为空时禁用）；达到上限全部禁用并提示。
  - 列表区：每项显示名称、正在使用标记 / 当前歌曲数（当前列表用播放器实际队列数）、「切换到此列表」；管理态显示「重命名」「删除播放列表」（仅剩一个禁用并显示「至少保留一个播放列表」）。
  - 重命名 `AlertDialog` + `OutlinedTextField`（空白名称禁用保存）；删除确认 `AlertDialog` 显示「删除「名称」？」，删除当前列表额外提示将切换到下一个列表，非当前列表提示删除后不可恢复；顶部 notice 横幅反馈已新建 / 已切换 / 已重命名 / 已删除 / 空列表等结果；底部关闭。
- 修改 `app/src/main/java/com/toolbox/allinone/media/MediaPlayerScreen.kt`（现 4332 行）
  - 播放页新增队列状态：`showQueues`、`queueNotice`、`queuesState = MusicQueueStore.load(context, 当前队列, 当前索引)`；`LaunchedEffect(state.queue, state.queueIndex)` 把播放器当前队列实时 `syncActive` 进当前列表并落盘（空队列不覆盖；只在播放器队列变化时触发，切换列表先改 activeId 再 `setQueue`，避免旧队列写回新列表）。
  - 本地 helper：`saveQueueProfiles` / `showQueueNotice` / `syncedQueueProfiles` / `loadQueueProfile(target, autoPlay)`（空列表 `stop()`，非空按 `currentIndex` 取首曲的音源/音质 `setQueue` 并可 `play()`）；`switchQueueProfile`（切换并 `play()`）、`createBlankQueueProfile`（新建空白并激活 + `stop()`）、`copyCurrentQueueProfile`（追加复制不打断）、`playInNewQueueProfile`（复制并激活播放）、`renameQueueProfile`、`deleteQueueProfile`（删除当前列表载入下一个列表，按原播放状态决定是否续播）。
  - 现有播放队列 `QueueSheet` 底部新增「播放列表」入口（与「关闭」并列），打开 `MusicQueuesSheet` 并传入全部回调；`QueueSheet` 参数新增 `onOpenQueues`。
  - 删除中途的 `pendingQueueLoadId` 守卫（`setQueue` 会应用本机元数据覆盖层，队列对象可能被改写，严格比较队列会导致守卫永远不解除；改为仅按 `state.queue` / `state.queueIndex` 触发）。
- 修改 `core/AppVersion.kt`：新增 `ANNOUNCEMENT_BODY_2026_12_25_R90` 与公告 `v2_6_music_queues_r90_2026_12_25`，置顶于 R89 之前。
- 修改 `ui/screens/OpenSourceScreen.kt`：置顶「R90 Voyage 1.1.5 播放列表（多播放队列）」分组，说明 `music_queues_*` 21 条、`qf_music_queues_v1`、不联网、不新增依赖/权限/Service。
- 修改 `README.md`：标题更新为 R90，新增 R90 条目（位于 R89 前），详细变更列表补 `CHANGELOG_v2.6_R90.md`。
- 修改 `tools/test_round319_music_sleep.py`：README 版本标题断言放宽为兼容 R89+，loop-state `task_id` 断言放宽为兼容 R89 / 后续 R9x（不改变 R89 节点与 loop 完成状态检查）。
- 新增 `tools/test_round320_music_queues.py`（749 行）：Voyage `music_queues_*` 21 条逐字比对（源码 `\$` 还原）、Python 镜像纯函数（默认/清洗/编号/新建/复制/重命名/切换/删除/同步 + 状态机流程）、Store/Sheet/Screen 契约、公告/开源/README/Manifest/Gradle/工具数 125/版本 2.6/26/Kotlin 括号平衡、R89/R88 测试兼容与 `.long-horizon` 节点。
- 工具中心仍 **125** 项；版本仍 2.6 / 26；未改路由、Room schema、Manifest、依赖或资产。

## 限制与未完成

- 未运行 Gradle 编译 / 测试 / 打包，未真机 / 模拟器验证；Kotlin / Compose 类型、`setQueue` 同步状态、`ModalBottomSheet` 嵌套滚动与焦点行为均为静态核对，不能替代编译与实际运行。
- **不持久化播放进度**：每个列表只保存歌曲列表与当前序号；切换/重开列表后从该列表当前歌曲起点播放（刚 `setQueue` 时播放器时长未知，调用 `seekTo` 会被夹到 0，故本轮不恢复进度）。
- 新建空白列表会调用 `stop()` 停止当前播放并清空当前播放器队列（不删除已保存列表）；空播放器队列不会覆盖当前列表已保存内容，再次播放新队列时会同步写入当前列表。
- 仅在播放页「播放队列」面板底部增加「播放列表」入口；音乐首页/发现页/迷你播放条未新增独立入口。
- 列表上限 10 个、至少保留 1 个；自动编号「播放列表 N」只避开已有同名，重命名允许同名（未做重名校验）；删除当前列表按原位置顺延到下一个，末尾删除回到第一个。
- 切换列表时把首曲保存的 `playbackSource` / `playbackQuality` 作为 `setQueue` 参数；实际播放仍由既有仓库层决定取链与音质回退，不保证与保存标签逐字一致。
- 列表与既有单队列持久化 `media_queue` 是两套存储：`media_queue` 仍由播放器仓库维护；R90 在播放页打开时按当前播放器队列同步当前列表，未改动仓库层持久化格式。
- 现有历史轮次 R87/R88 个别旧文案中未转义的 `%1$s` / `%1$d` 仍在，不属本轮范围；R90 新文件与公告均已避开或转义。
- 新增 Kotlin 文件未出现参考品牌名；静态核对不能替代编译与真机验收。

## 校验

- `python3 tools/test_round320_music_queues.py`
- `python3 tools/test_round319_music_sleep.py`（README 标题与 loop-state task_id 断言已放宽为 R89+）
- `python3 tools/test_round318_music_report.py`
- `python3 tools/test_round317_lyrics_offset.py`
- `python3 tools/test_round316_music_daily_picks.py`
- 详情报告：`reports/ROUND320_R90_VOYAGE_MUSIC_QUEUES_20261225.md`

<!-- CHANGELOG_END:CHANGELOG_v2.6_R90.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R89.md -->

## CHANGELOG_v2.6_R89

# CHANGELOG · 清风工具箱 v2.6 R89（睡眠定时增强：渐弱 / 结束前提醒 / 延长与重新定时）

日期：2026-12-25
版本：保持 v2.6 / `versionCode 26`（不升版本号）
参考：Voyage 官方 1.1.5 解包中文资源 `music_sleep_*`（13 条，`res/values-b+zh+Hans/strings.xml` 第 7657–7669 行）

> 按用户长期约束：本轮**未运行 Gradle 编译 / 测试 / 打包（未编译、未打包）**，未使用平台浏览器，未复制 Voyage APK 内代码或资源，未调用任何 Voyage 在线接口；未新增工具（工具中心仍 125 项），未新增依赖 / 权限 / Service / 资产；**静态核对不能替代编译与真机验收**。

## 新增 / 修改

- 新增 `app/src/main/java/com/toolbox/allinone/media/MusicSleep.kt`（132 行，纯 Kotlin，不引用 Android API）
  - `MusicSleepText`：逐条落地 `music_sleep_*` 13 条中文文案：`睡眠定时`、`时长`、`开始定时`、`取消定时`、`延长 %1$d 分钟`、`重新定时`、`渐弱停止`、`结束前逐渐降低音量`、`渐弱时长`、`%1$s 停止播放`、`结束前提醒`、`不提醒`、`关`（模板占位符保留并正确转义 `$`）。
  - `MusicSleepConfig(durationMinutes, fadeSeconds, warnMinutes)` + `sanitized()`：时长 1–240 分钟、渐弱 0–120 秒且不超过总时长、提醒 0–60 分钟且不超过总时长；提供 `DURATION_OPTIONS = 10/20/30/45/60/90`、`FADE_OPTIONS = 0/10/20/30/60`、`WARN_OPTIONS = 0/1/3/5`、`EXTEND_OPTIONS = 5/10/20/30`。
  - `MusicSleep` 纯函数：`endAtMs`、`remainingMs`、`extended`（总时长封顶 1440 分钟、非正分钟不延长）、`effectiveFadeMs`、`shouldWarn`、`fadeVolume`（按剩余时间/渐弱时长线性 0–1）、`tickDelayMs`（渐弱窗口 100ms、倒计时 1s 采样）、`formatClock` / `endAtLabel`、`durationLabel` / `fadeLabel` / `warnLabel` / `warnLabelShort`；补充自有提醒/设置文案（`睡眠定时将在 %1$d 分钟后结束播放`、`渐弱与提醒设置`）。
  - `MusicSleepStatus(active, config, endAtMs, totalMinutes, warned)` 运行状态快照。
- 重写 `app/src/main/java/com/toolbox/allinone/media/MusicSleepTimer.kt`（228 行）
  - 新增 `MusicSleepStore`（`qf_music_sleep_v1`）：本机 SharedPreferences 保存时长 / 渐弱 / 提醒配置，读取与保存均经 `MusicSleep.sanitize`，损坏或越界值回退安全范围。
  - `MusicSleepTimer` 保留进程级单例与 `activeMinutes` 兼容属性，新增 `status: StateFlow<MusicSleepStatus>`、`warningMinutes: StateFlow<Int?>`；保留旧 `start(media, minutes)` 重载（20 秒渐弱、不提醒、无通知上下文）与 `cancel(media)` 签名（`MediaPlaybackRepository` 无需改动）。
  - 新 `start(context, media, config)` / `restart(context, media, config)`：同步写入结束时间与状态后启动协程；`extend(media, minutes)` 仅在定时进行中生效，动态后移 `endAtMs`、同步总分钟数并重置已提醒标记；`cancel` 取消协程、恢复音量 1f、撤回提醒通知并保留上次配置。
  - 计时循环动态读取 `endAtMs`：延长时若原先处于渐弱窗口会恢复音量 1f 并后移渐弱起点；到点 `media.pause()` 并恢复音量 1f；渐弱时长 0 时不改变音量。
  - 结束前提醒：触发时写入 `warningMinutes` 供播放页即时提示，同时在已授予 `POST_NOTIFICATIONS` 时经既有 `MusicPlaybackService.ensureChannel`（`media_playback` 渠道）与 `R.drawable.ic_notify_music` 发一条普通通知（固定 ID `1002`，不新增权限/渠道/Service）；未授权时静默跳过通知，仅保留应用内提示；开始 / 取消 / 延长 / 到点会撤回或重置提醒。
  - 不新增 `AlarmManager`、`WorkManager`、`BroadcastReceiver`、Service 或权限；进程被回收后不保留计时（未做跨进程持久化定时）。
- 新增 `app/src/main/java/com/toolbox/allinone/media/MusicSleepSheet.kt`（267 行，Compose `ModalBottomSheet`）
  - 未开启：显示「睡眠定时」、时长选择、`渐弱停止` 说明与「渐弱时长」、结束前提醒选择、「开始定时」按钮；选择值经 `sanitized()` 后交给页面保存并启动。
  - 进行中：摘要卡显示「`HH:mm 停止播放`」、时长、渐弱时长、结束前提醒（`不提醒` 或 `N 分钟`，短标签使用 `关`）；提供「延长 5/10/20/30 分钟」、「重新定时」与「取消定时」。
  - 复用 `QfPopupDefaults.sheetShape`、`MaterialTheme` 与既有 `TextButton`，未新增依赖或自定义绘制。
- 修改 `app/src/main/java/com/toolbox/allinone/media/MediaPlayerScreen.kt`
  - 接入 `MusicSleepTimer.status` / `warningMinutes` 与 `MusicSleepStore.load(context)`；监听提醒分钟数并在播放页顶部消息条显示「睡眠定时将在 N 分钟后结束播放」约 3.5 秒。
  - 删除旧 `TimerSheet` 与 `MusicSleepTimer.start(container.media, minutes)` 调用；新增 `startSleep(config)`（保存配置、启动、提示「HH:mm 停止播放」）、`extendSleep(minutes)`、`applySleep(minutes)`（0 取消，>0 沿用当前渐弱/提醒配置启动）；空档位提示改为「已取消睡眠定时」。
  - 底部「定时」入口打开 `MusicSleepSheet`；「更多」面板的睡眠定时区改用 `MusicSleepText.TITLE` 与 `MusicSleep.DURATION_OPTIONS` 快捷档位，并新增「渐弱与提醒设置」按钮切换到完整面板。
- 修改 `core/AppVersion.kt`：新增 `ANNOUNCEMENT_BODY_2026_12_25_R89` 与公告 `v2_6_music_sleep_r89_2026_12_25`，置顶于 R88 之前。
- 修改 `ui/screens/OpenSourceScreen.kt`：置顶「R89 Voyage 1.1.5 睡眠定时增强」分组，说明 `music_sleep_*`、`qf_music_sleep_v1`、不联网、不新增依赖/权限/Service。
- 修改 `README.md`：标题更新为 R89，新增 R89 条目（位于 R88 前）。
- 修改 `tools/test_round318_music_report.py`：README 版本标题断言由固定 R88 放宽为 `R(8[8-9]|9\d+)` 正则，保留 v2.6 / versionCode 26 约束。
- 新增 `tools/test_round319_music_sleep.py`。
- 工具中心仍 **125** 项；版本仍 2.6 / 26；未改路由、Room schema、Manifest、依赖或资产。

## 限制与未完成

- 未运行 Gradle 编译 / 测试 / 打包，未真机 / 模拟器验证；Kotlin / Compose 类型、协程取消、通知权限与厂商通知栏行为均为静态核对，不能替代编译与实际运行。
- 结束前提醒依赖已授予的通知权限：未授权时不会主动申请，也不会发系统通知，仅播放页前台显示消息；通知复用既有 `media_playback` 低重要性渠道，是否响铃/振动由系统渠道设置决定，不保证强提醒。
- 定时器是进程级协程实现：应用进程被系统回收或用户强行停止后计时不保留，也没有闹钟/WorkManager 兜底；播放期间由既有前台播放服务保活，但暂停后若进程被回收，定时同样失效。
- 本轮只在 `MediaPlayerScreen` 的睡眠定时入口生效；电台页 / 影厅 / 在线影厅的各自定时关闭保持原逻辑，未统一迁移。
- 「重新定时」使用上次启动时保存的配置（保存的时长为原始时长，不包含本次延长增加的分钟）；延长后的总分钟数只存在当前会话，回写配置仍保留初始时长/渐弱/提醒。
- 时长为 1–240 分钟，渐弱 0–120 秒且不超过总时长，提醒 0–60 分钟且不超过总时长；总时长经多次延长封顶 24 小时（1440 分钟），达到上限后「延长」无效果。
- 界面上的「HH:mm 停止播放」按设备本地时区格式化；跨时区或系统时间被手动修改时，倒计时以协程的单调等待为主，不保证结束时间标签同步刷新。
- 提醒通知使用固定 ID `1002` 与 `setOnlyAlertOnce(true)`；在系统通知栏中连续更新时可能不重复提示，未在真机验证各 Android 版本的实际提醒效果。
- 新增 Kotlin 文件未出现参考品牌名；旧 `MusicPlaybackRepository` 调用 `MusicSleepTimer.cancel(this)` 的兼容路径保持不变。

## 校验

- `python3 tools/test_round319_music_sleep.py`
- `python3 tools/test_round318_music_report.py`（README 标题断言已放宽为 R88+）
- `python3 tools/test_round317_lyrics_offset.py`
- `python3 tools/test_round316_music_daily_picks.py`
- `python3 tools/test_round315_radio_voyage.py`
- 详情报告：`reports/ROUND319_R89_VOYAGE_MUSIC_SLEEP_20261225.md`

<!-- CHANGELOG_END:CHANGELOG_v2.6_R89.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R88.md -->

## CHANGELOG_v2.6_R88

# CHANGELOG · 清风工具箱 v2.6 R88（听歌报告：周 / 月 / 年 + 本地分享图）

日期：2026-12-25
版本：保持 v2.6 / `versionCode 26`（不升版本号）
参考：Voyage 官方 1.1.5 解包中文资源 `music_report_*`（33 条，`res/values-b+zh+Hans/strings.xml` 第 7562–7594 行）

> 按用户长期约束：本轮**未运行 Gradle 编译 / 测试 / 打包（未编译、未打包）**，未使用平台浏览器，未复制 Voyage APK 内代码或资源，未调用任何 Voyage 在线接口；未新增工具（工具中心仍 125 项），未新增依赖 / 权限 / Service / 资产；**静态核对不能替代编译与真机验收**。

## 新增 / 修改

- 新增 `app/src/main/java/com/toolbox/allinone/media/MusicReport.kt`
  - `MusicReportText`：逐字对齐 `music_report_*` 标签与模板（`比上期少 %1$s`、`比上期多 %1$s`、`%1$s %2$s 次` 保留原始占位符）；分享图脚注按本项目规则改为「清风工具箱 · 听歌报告」；不设登录门槛，副标题为「本机播放会话 · 无需登录」。
  - `MusicReportPeriod`（周 / 月 / 年）与 `MusicReportRanges.rangeFor()`：周一为一周起点；支持上一期 / 下一期偏移（范围 `-600..0`），生成周期标签（周标签跨年时显示双年份）。
  - `MusicReportBuilder.build()`：纯 Kotlin 聚合 Room 播放会话 → 播放次数、听歌时长（分钟向上取整）、活跃天数、歌曲数、歌手数、新歌 / 新歌手、新认识的歌手（最多 12 位）、最常听歌曲 / 歌手 Top 5（按播放次数→时长→名称排序）、第一首、听得最多的一天、最晚的一次（周期内播放开始时间的最大时钟时刻）、单曲循环（`《歌名》 N 次`）、6 段时段分布 / 7 天星期分布 / 12 个月月份分布、较上期播放次数变化。
  - 新歌 / 新歌手按**本机全部媒体播放会话中首次出现的周期**判定；无歌手元数据不进入歌手榜 / 新歌手，也不伪造名称。
  - 无网络访问：只使用 `java.time`、`java.util.Locale` 与 Kotlin 标准库。
- 新增 `app/src/main/java/com/toolbox/allinone/media/MusicReportImage.kt`
  - 纯 Android `Canvas` 在本地绘制 1080×1440 深色报告分享图（标题、听歌时长、汇总、Top 歌曲 / 歌手、第一首 / 听得最多的一天 / 最晚的一次 / 单曲循环、清风脚注）。
  - PNG 保存到 `cache/logs/music_report/music_report_<period>_<endMs>.png`（写入前清理旧图），复用工程既有 `FileProvider` 的 `cache_logs` 路径（`feature-yunx/src/main/res/xml/file_paths.xml`，authority `${context.packageName}.fileprovider`），不新增 Manifest provider，不申请存储权限。
  - `shareIntent()` 生成 `ACTION_SEND` + `image/png` + `FLAG_GRANT_READ_URI_PERMISSION`。
- 新增 `app/src/main/java/com/toolbox/allinone/media/MusicReportScreen.kt`
  - 顶栏返回 + 刷新；周 / 月 / 年切换（切周期重置到本期）；上一期 / 下一期（到达 `MIN_OFFSET` / `MAX_OFFSET` 时禁用）。
  - 加载态、空态（「这段时间没有听歌记录」）、异常重试态；Hero 卡（周期、较上期变化、播放次数 / 分钟 / 活跃天数、隐私说明）；2×2 亮点卡；3×2 指标卡；「新认识的歌手」卡；最常听歌曲 / 歌手卡；分布柱图卡（周报仅时段分布，月报增加星期分布，年报再增加月份分布）；「分享报告」按钮（生成中禁用，失败提示「生成图片失败」）。
  - 数据读取：`container.previewUsage.mediaSessions(0L, range.endMs - 1L)`；歌手/标题按 `PlayHistory` 的 URI 优先、唯一歌名回退补齐；关联不到显示「未知歌手」。
- 修改 `domain/MediaRepository.kt`：新增只读投影 `MediaPlaybackSession` 与 `PreviewUsageGateway.mediaSessions(start, end)`（默认 `emptyList()`，不暴露 Room 实体）。
- 修改 `data/db/PreviewUsageDao.kt`：新增 `mediaSessionsBetween(start, end)` 只读查询（`usageType = 'media'`，按 `startedAt ASC`），不改表结构、不改数据库版本。
- 修改 `data/repository/PreviewUsageRepository.kt`：实现 `mediaSessions()`，`end < start` 返回空列表，映射为 `MediaPlaybackSession`。
- 修改 `ui/QfRoutes.kt`：新增 `MUSIC_REPORT = "music_report"`。
- 修改 `ui/MainScreen.kt`：注册 `MUSIC_REPORT` 路由并包音乐主题 `musicColorScheme`。
- 修改 `media/MusicMineScreen.kt`：「你的音乐」新增「听歌报告」入口（位于「听歌识曲」之后）。
- 注意：R87 的 `LyricsOffsetStore` / 播放器歌词偏移逻辑未改动；工具中心仍 **125** 项。

## 限制与未完成

- 未运行 Gradle 编译 / 测试 / 打包，未真机 / 模拟器验证；Kotlin/Compose 类型、Room 查询注解、Canvas 绘制与 FileProvider 分享路径均为静态核对，不能替代编译与实际运行。
- 报告只统计 `preview_usage` 中 `usageType = "media"` 的播放会话（每次会话需播放超过 1 秒才入库）；历史数据从该表已有记录开始，不回溯补造过去事件。
- `preview_usage.fileName` 只存标题；歌手来自最近播放（最多 100 条）按 URI / 唯一歌名关联，清空最近播放或超出 100 条后可能显示「未知歌手」，Top 歌手 / 新歌手会相应减少。
- 清除最近播放（`PlayHistory.clear`）不会删除 `preview_usage` 报告会话；本轮未新增清除报告入口，报告中已用说明文字告知。
- 「新歌 / 新歌手」以本机有记录以来的首次出现周期为准；首次使用报告时所有本机记录都可能计为新歌 / 新歌手。
- 「最晚的一次」取周期内播放开始时间最晚的时钟时刻（例如 23:40 晚于 00:10），不是最后一次播放的时间戳。
- 听歌时长分钟数按毫秒向上取整；上期对比按播放次数（不是分钟）。
- 分享图：画布文字为系统 sans-serif，超长文本按宽度截断加省略号；仅支持图片分享；缓存目录复用既有 `cache_logs` 路径；未在真机确认 FileProvider 授权与各厂商分享面板兼容性。
- 不迁移 / 不改动 Voyage 的登录态（`music_report_signed_out` 不适用）；分享脚注不使用参考品牌。

## 校验

- `python3 tools/test_round318_music_report.py`
- `python3 tools/test_round317_lyrics_offset.py`（已把 README 标题断言放宽到至少 R87）
- `python3 tools/test_round316_music_daily_picks.py`
- `python3 tools/test_round315_radio_voyage.py`
- 详情报告：`reports/ROUND318_R88_VOYAGE_MUSIC_REPORT_20261225.md`

<!-- CHANGELOG_END:CHANGELOG_v2.6_R88.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R87.md -->

## CHANGELOG_v2.6_R87

# 清风工具箱 v2.6 · R87 变更记录（Voyage 1.1.5 歌词偏移持久化 · 单曲 + 全局）

日期：2026-12-25
版本：`versionName = "2.6"`、`versionCode = 26`（保持不变）
范围：参考官方最新 **Voyage 1.1.5** 的 `music_lyrics_offset_*` 中文字符串语义，把清风播放页歌词页原本仅本次播放内存态的歌词偏移升级为**本机持久化**：支持「全部歌曲偏移」+「单曲偏移」叠加、快捷 ±0.2s 调整、偏移设置弹窗、「已调整 N 首」与「清除全部单曲偏移？」二次确认；完全本地、不联网。

> 重要：按用户长期约束，**本轮未运行 Gradle / compile / test / assemble / 打包 / 构建**，未进行真机安装，也未使用平台浏览器。以下为源码、交互接线与文档交付；静态核对与 Python 镜像不能替代编译和真机验收。

## 一、背景与依据

- 事实：`/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml` 第 7151–7160 行含完整的 `music_lyrics_offset_*` 中文串：
  - `music_lyrics_offset_clear_confirm` = 清除全部单曲偏移？
  - `music_lyrics_offset_earlier` = 歌词提前
  - `music_lyrics_offset_earlier_value` = 提前 %1$s 秒
  - `music_lyrics_offset_global` = 全部歌曲偏移
  - `music_lyrics_offset_later` = 歌词延后
  - `music_lyrics_offset_later_value` = 延后 %1$s 秒
  - `music_lyrics_offset_none` = 未调整
  - `music_lyrics_offset_track` = 调整歌词时间
  - `music_lyrics_offset_tracks` = 单曲偏移
  - `music_lyrics_offset_tracks_count` = 已调整 %1$d 首
- 事实：清风 `media/MediaPlayerScreen.kt` 的 `LyricsPage` 此前只有 `var lyricOffsetMs by rememberSaveable(audioUri) { mutableIntStateOf(0) }`，偏移仅存在于当前页面内存，退出歌词页/切换歌曲/重启后不保留，也没有全局偏移和单曲管理。
- 【决策】R87 选「歌词偏移持久化」落地：
  - 新增 `media/LyricsOffsetStore.kt` 公共层（纯本地 SharedPreferences + `org.json`，无网络调用）；
  - 以「全部歌曲偏移 + 单曲偏移」两层叠加，`effectiveOffset = clamp(global + track, ±10s)`；
  - 单曲键：本地 `content://` / `file://` 曲目用 URI（文件稳定、不依赖晚到元数据）；在线曲目优先用归一化「歌名 + 歌手」，同一首歌跨音源共享单曲偏移；标题为空回退 URI，再回退 `unknown`；
  - 播放页歌词页保留 `-0.2s / +0.2s / 归零` 快捷按钮，新增摘要行与「偏移设置」弹窗、`已调整 N 首`、`清除全部单曲偏移？` 二次确认（只清单曲、保留全局）；
  - 不新增工具（工具中心仍 125 项），不新增依赖/权限/Service/资产，版本号保持 2.6 / 26。

## 二、实现内容

### 1. 新增 `media/LyricsOffsetStore.kt`（177 行）

| 能力 | 实现 |
|---|---|
| 文案常量 | `LyricsOffsetText` 定义与 Voyage 1.1.5 `music_lyrics_offset_*` 逐字对应的 10 条中文串/模板（`%1$s`、`%1$d` 原样保留，`String.format(Locale.ROOT, ...)` 格式化）；另定义自有 UI 串（偏移设置 / 归零 / 清除全部单曲偏移 / 清除 / 取消 / 完成 / 说明） |
| 数据模型 | `LyricsOffsetSettings(globalMs: Int = 0, trackOffsets: Map<String, Int> = emptyMap())`；`trackOffset(key)`、`effectiveOffset(key)`、`adjustedTrackCount` |
| 边界与清洗 | `MAX_OFFSET_MS = 10_000`（±10 秒）、`STEP_MS = 200`、`MAX_TRACKS = 500`、`MAX_KEY_LENGTH = 512`；`sanitized()` 全局/单曲夹紧 ±10 秒、键 trim 截 512、去空键、丢弃 0 偏移、单曲最多 500 条 |
| 调整 API | `withGlobal(ms)`、`adjustGlobal(deltaMs)`、`withTrack(key, ms)`、`adjustTrack(key, deltaMs)`（先 trim/截断 key 再叠加并夹紧）、`clearTrack(key)`、`clearAllTracks()`（保留全局） |
| 单曲键 | `lyricsTrackKey(uri, title, artist)`：`content://` / `file://` → `uri:<rawUri>`；在线标题非空 → `song:<title.lowercase>|<artist.lowercase>`；标题空 → `uri:<rawUri>`；全空 → `unknown` |
| 格式化 | `formatLyricsOffsetSeconds`（一位小数）、`formatLyricsOffsetSigned`（`+0.2s` / `-0.2s` / `0.0s`）、`formatLyricsOffsetLabel`（0 → 未调整，正 → 延后 X 秒，负 → 提前 X 秒）、`formatLyricsOffsetTracksCount`（已调整 N 首） |
| 存储 | `LyricsOffsetStore`：SharedPreferences `qf_lyrics_offset_v1` / key `offsets_json`；`encode` 写 `globalMs` 与 `trackOffsets` 对象；`decode` 读回后统一 `sanitized()`；`load` 损坏 JSON 用 `runCatching { decode(raw) }.getOrDefault(LyricsOffsetSettings())` 回退默认；`save` 写入前 `sanitize` |

离线核对：`LyricsOffsetStore.kt` 无 `java.net` / `HttpURLConnection` / `okhttp` / `URL(` / `http://` / `https://` / Retrofit 等网络调用，仅依赖 `android.content.Context`、`org.json.JSONObject` 与 `java.util.Locale`。

### 2. 修改 `media/MediaPlayerScreen.kt`（`LyricsPage` 与偏移弹窗）

- 状态：移除 `var lyricOffsetMs by rememberSaveable(audioUri) { mutableIntStateOf(0) }`；改为：
  - `val trackKey = remember(audioUri, state.title, state.artist) { lyricsTrackKey(audioUri.toString(), state.title, state.artist) }`；
  - `var offsetSettings by remember { mutableStateOf(LyricsOffsetStore.load(context)) }`；
  - `val trackOffsetMs = offsetSettings.trackOffset(trackKey)`、`val globalOffsetMs = ...`、`val lyricOffsetMs = offsetSettings.effectiveOffset(trackKey)`；
  - `fun persistOffsetSettings(next)` 统一 `sanitized()` 后更新状态并 `LyricsOffsetStore.save(context, safe)`；
  - `LaunchedEffect(lyricInfo, lyricOffsetMs) { onInfo(lyricInfo.copy(offsetMs = lyricOffsetMs)) }`，外层设置面板「时间偏移」仍实时同步有效偏移。
- 逐字渲染：`displayedLyrics = remember(lyrics, lyricOffsetMs)` 逻辑不变，仍把 `timeMs`、`words.startMs`、`romanizationWords.startMs` 加 `shift` 并 `coerceAtLeast(0L)`；差异是 `lyricOffsetMs` 现在来自持久化设置的全局 + 单曲叠加。
- 歌词页快捷行：「歌词偏移」+ `-0.2s` + 有效偏移 + `+0.2s` + 单曲非 0 时的「归零」（只清本曲）；下方摘要行显示「单曲偏移 {提前/延后/未调整} · 全部歌曲偏移 {…}」与「偏移设置」按钮。
- 新增 `LyricsOffsetSettingsDialog`（AlertDialog，标题「调整歌词时间」）：
  - 说明：`STEP_HINT`「正值让歌词延后，负值让歌词提前；单曲偏移会叠加在全部歌曲偏移上。」
  - `LyricsOffsetAdjustBlock` 两行：「全部歌曲偏移」与「单曲偏移」，各自显示格式化值、`-0.2s` / `+0.2s` / 非 0 时可「归零」；
  - 显示「单曲偏移 · 已调整 N 首」与「本曲生效偏移：{…}」；
  - 「清除全部单曲偏移」按钮（无单曲偏移时 disabled）触发第二个 AlertDialog：「清除全部单曲偏移？」+ 说明「仅清除全部单曲偏移，全部歌曲偏移会保留。」，确认才调用 `clearAllTracks()`；取消/点外部关闭不修改。
- 复用现有组件：`AlertDialog`、`TextButton`（项目 `QfTextButton` 别名）、`MaterialTheme` 颜色；未新增依赖/图标库。

### 3. 测试与文档接线

- 新增 `tools/test_round317_lyrics_offset.py`（440 行）：Voyage 10 条 `music_lyrics_offset_*` 逐字对照；`LyricsOffsetStore.kt` 离线与边界契约；`MediaPlayerScreen.kt` 持久化接线与旧内存状态移除；Python 镜像测试单曲键（本地/在线/同歌跨源/空标题）、清洗夹紧/500 上限/512 键截断、叠加夹紧、调整与清除、文案格式化、JSON 往返与损坏回退；公告/开源分组/README/工具数 125/版本 2.6/26；括号配平；长程节点。
- 更新 `tools/test_round316_music_daily_picks.py` 一行：R86 当时把 README 当前版本标题硬编码为 `R86 持续增强`，R87 更新为 `R87 持续增强` 后旧断言会误报；改为正则允许 `R86` 及以上（`R(8[6-9]|9\d+)`）且仍要求 `v2.6 / versionCode 26`，语义是「版本不升、R86 条目保留」，R86 其余断言不动。
- `core/AppVersion.kt`：新增并置顶 R87 公告（id `v2_6_lyrics_offset_r87_2026_12_25`，标题「2.6 增强：歌词偏移持久化（单曲 + 全局）」），声明未新增工具 125 / 未新增依赖权限 / 未编译。
- `ui/screens/OpenSourceScreen.kt`：置顶 R87 分组「R87 Voyage 1.1.5 歌词偏移持久化」，声明仅参考字符串语义、自有实现、不联网。
- `README.md`：当前版本标题改 R87，新增 R87 增强说明与详细变更索引。

## 三、修改与新增文件

| 文件 | 变更 |
|---|---|
| `app/src/main/java/com/toolbox/allinone/media/LyricsOffsetStore.kt` | 新增（177 行）：文案、偏移模型/清洗、单曲键、格式化、SharedPreferences JSON 存储 |
| `app/src/main/java/com/toolbox/allinone/media/MediaPlayerScreen.kt` | 修改：`LyricsPage` 偏移改持久化；快捷行/摘要行；`LyricsOffsetSettingsDialog`、`LyricsOffsetAdjustBlock` 与清除确认弹窗 |
| `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt` | 修改：新增并置顶 R87 公告 |
| `app/src/main/java/com/toolbox/allinone/ui/screens/OpenSourceScreen.kt` | 修改：置顶 R87 参考分组 |
| `README.md` | 修改：当前版本改 R87，新增 R87 说明与索引 |
| `tools/test_round317_lyrics_offset.py` | 新增（440 行）：R87 静态契约 + Voyage 文案逐字对照 + Python 镜像测试 |
| `tools/test_round316_music_daily_picks.py` | 修改：README 版本标题断言放宽为 R86 及以上（仍固定 v2.6/26） |
| `CHANGELOG_v2.6_R87.md`、`reports/ROUND317_R87_VOYAGE_LYRICS_OFFSET_20261225.md` | 本轮变更记录与报告 |

## 四、验证

- `python3 tools/test_round317_lyrics_offset.py`：检查 Voyage `music_lyrics_offset_*` 10 条中文字符串、离线约束、边界/叠加/清除/格式化/JSON 镜像、播放页持久化接线、公告/开源分组/README、工具数 125、版本 2.6/26、Kotlin 括号配平、长程节点。
- `python3 tools/test_round316_music_daily_picks.py`：R86 回归通过（含放宽后的 README 标题断言）。
- `python3 tools/test_round315_radio_voyage.py`：R85 回归通过。
- 未运行 Gradle/compile/test/assemble/打包/构建；未真机安装；未使用平台浏览器。静态核对不能替代编译与真机验收。

## 五、明确限制与非目标

- **未编译**：`LyricsOffsetStore.kt` 与 `MediaPlayerScreen.kt` 的 Kotlin/Compose 改动尚未经过编译器验证；静态括号配平不能替代编译。风险点：`AlertDialog` 与 `QfTextButton` 参数、`rememberSaveable { mutableStateOf(false) }` 自动 Saver、Composable 内局部函数 `persistOffsetSettings` 捕获状态、`Row` 内 `Modifier.weight(1f, fill = false)`。
- **未真机**：弹窗布局宽度、窄屏摘要行省略、清除确认叠加弹窗、切歌后单曲偏移切换、重启后读取持久化均未实机验证。
- **偏移语义**：正偏移为「歌词延后」（时间轴 +ms），负偏移为「歌词提前」（时间轴 -ms）；全部歌曲偏移与单曲偏移叠加后限制在 ±10 秒内；单曲最多保存 500 首，超出按存储顺序截断。
- **单曲键冲突**：在线曲目按归一化「歌名 + 歌手」共享，同名同歌手的不同版本（现场/伴奏）可能共用单曲偏移；本地文件按 URI 独立，同一首歌本地与在线不共享。
- **数据范围**：只存本机 SharedPreferences，卸载/清除应用数据会丢失；不联网、不上传、不跨设备同步。
- **未新增工具**（工具中心仍 125 项）、未新增依赖/权限/Service/资产；版本号保持 2.6 / 26；未编译/未打包/未真机。
- 【下一步建议】获得编译授权后先跑 `python3 tools/test_round317_lyrics_offset.py` 与增量编译，再真机验收歌词页偏移快捷按钮、偏移设置弹窗、清除全部单曲偏移、切歌/重启持久化与设置面板「时间偏移」同步。

## 六、经验与长程记录

- 经验：`/home/user/.doubao/agent_mode/workspace/experience/qingfeng-toolbox-r87-lyrics-offset.md`
- 报告：`reports/ROUND317_R87_VOYAGE_LYRICS_OFFSET_20261225.md`
- 长程：`.long-horizon/brain/` R87 任务/决策/模式/里程碑节点与 `graph-index.json`、`loop-state.json`。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R87.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R86.md -->

## CHANGELOG_v2.6_R86

# 清风工具箱 v2.6 · R86 变更记录（Voyage 1.1.5 音乐每日推荐 · 本地口味画像）

日期：2026-12-25
版本：`versionName = "2.6"`、`versionCode = 26`（保持不变）
范围：参考官方最新 **Voyage 1.1.5** 的 `music_daily_*` 中文字符串语义，新增清风自有「音乐每日推荐（本地口味画像）」：用本机 `PlayHistory`（最近播放/累计次数）、`MusicFavorites`（在线收藏）与 `LibrarySong`（MediaStore 本地曲库）生成今日推荐；完全本地、不联网、不上传听歌数据。

> 重要：按用户长期约束，**本轮未运行 Gradle / compile / test / assemble / 打包 / 构建**，未进行真机安装，也未使用平台浏览器。以下为源码、交互接线与文档交付；静态核对与 Python 镜像不能替代编译和真机验收。
>
> 口径说明：R85 曾记录 `music_daily_plugin_off` 需要完整插件体系、暂不做；R86 不硬做 MusicFree 插件，而是在「推荐来源」中如实显示 Voyage 字符串「已停用的插件」，并注明本期仅使用本地曲库/收藏/最近播放。风格偏好为**标题/歌手/专辑关键词估算**，不做音频声学识别；完播率历史未记录，如实显示「暂未记录」。

## 一、背景与依据

- 事实：`/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml` 含整套 `music_daily_*` 中文文案（约 6517–6584 行），包括：`每日推荐 / 今日推荐 / 依据收听偏好挑选 / 在首页显示 / 每日数量 / 探索比例 / 学习轮次 / 口味画像 / 收听记录不足 / 常听歌手 / 偏好风格 / 收听次数 / 收听时长 / 收听时段 / 完播率 / 不推荐的歌手 / 暂无 / 清除听歌记录与学习结果 / 清除 / 清除后将重新学习收听偏好。/ 已清除听歌记录 / 不想听这首 / 不再推荐该歌手 / 已更新推荐偏好 / 换一批 / 播放每日推荐 / 暂无推荐 / 推荐设置 / 风格偏好 / 点按一次喜欢，再点按不推荐 / 喜欢 / 不推荐 / 推荐来源 / 已停用的插件 / 风格识别 / 立即识别 / 正在识别 / 识别完成 / 识别失败 / 没有可识别的新歌曲 / 上次识别 %1$s`，以及理由/标题模板（`常听歌手 %1$s`、`探索 %1$s`、`探索新歌手`、`新歌推荐`、`热门推荐`、`重温收藏`、`适合%1$s`、`与《%1$s》相似`、`偏好风格 %1$s`、`不再推荐%1$s`、`%1$s精选`、`%1$s与%2$s`、`%1$s 小时`）。
- 事实：清风已有可复用的本地数据：`media/PlayHistory.kt`（SharedPreferences `music_play_history`，最多 100 条，含 uri/title/artist/album/durationMs/playedAt/playCount）、`MusicFavorites`（`music_favorites` 内的 `OnlineSong` 列表）、`LibrarySong` / `scanAudioLibrary`（MediaStore 音频）、`MusicPlaybackController.startSong`（在线收藏单曲取链）与 `container.media.setQueue/play`（本地歌曲队列）。
- 事实：R85 之后清风 `music_daily_*` 对应功能为零；音乐发现页已有 `dailyRecommendation` 在线推荐货架，但依赖在线接口、不可解释、不能反馈偏好。
- 【决策】R86 做「本地口味画像 + 可解释推荐」而不是硬做 MusicFree 插件体系：
  - 只读本机历史/收藏/本地曲库，**不新增网络请求**、不传听歌数据；
  - 每日数量 10 / 20 / 30，探索比例 0 / 20 / 40；确定性排序，同日同偏好同结果，「换一批」优先避开上一批；
  - 推荐理由透明可见；单曲可反馈「不想听这首 / 不再推荐该歌手 / 不再推荐某风格」；风格可三态（喜欢 / 不推荐 / 中性）；可清除学习结果并二次确认；
  - 新增路由 `MUSIC_DAILY = "music_daily"`，入口放在发现页推荐频道（`MusicDailyHomeBanner`，受「在首页显示」控制）与「音乐 → 我的 → 你的音乐」；**不新增工具**（工具中心仍 125 项），不新增依赖/权限/Service/资产，版本号保持 2.6 / 26。

## 二、实现内容

### 1. 新增 `media/MusicDailyPicks.kt`（647 行）

| 能力 | 实现 |
|---|---|
| 文案常量 | `MusicDailyText` 集中定义与 Voyage 1.1.5 `music_daily_*` 逐字对应的中文串（含 `已停用的插件`）及理由/标题模板；`DAILY_STYLES = ["流行","摇滚","民谣","电子","说唱","轻音乐","古风","ACG","爵士","古典","R&B"]`、`DAILY_COUNTS = [10,20,30]`、`DAILY_EXPLORE_OPTIONS = [0,20,40]` |
| 偏好存储 | `DailyPreferences(enabled, count, explorePercent, likedStyles, blockedStyles, blockedArtists, blockedTracks, refreshSalt, lastDay, lastKeys, lastRecognizedAt, lastRecognizedCount)`；`MusicDailyStore` 使用 SharedPreferences `music_daily_picks_v1` / key `prefs_json`，`org.json` 编解码，损坏 JSON `runCatching` 回退默认；`reset(context, keepEnabled)` 保留首页显示开关，重置数量/探索/反馈/学习/识别记录 |
| 清洗规则 | `sanitized()`：数量非法回退 20；探索比例非法回退 20；风格仅保留 `DAILY_STYLES` 内值且不推荐优先于喜欢；歌手去空去重截 100；曲目 key 截 200；`lastKeys` 截 80；`refreshSalt` 非负；识别时间/数量非负 |
| 候选合并 | `DailyCandidate` + `buildDailyCandidates(library, favorites, history)`：本地 `local:<uri>`、收藏 `online:<id>`（携带 `onlineSong`、`isFavorite=true`）、历史 `history:<uri>`（仅 http/https/content/file）；按 `title|artist` 规范化合并；旧有可用 uri 优先；旧无 `onlineSong` 才接受新 uri，避免在线收藏被历史过期直链覆盖；合并 playCount / lastPlayedAt / dateAddedMs / isFavorite / style |
| 口味画像 | `DailyTaste` + `buildDailyTaste(...)`：常听歌手（历史 playCount 权重 + 收藏 +1，排除未知歌手与不推荐歌手）、偏好风格（历史/收藏关键词估算 + 喜欢风格权重 2）、收听时段（`dailyPeriodForHour`：5–10 清晨 / 11–16 午后 / 17–22 夜晚 / 其余深夜）、总播放次数、估算时长（`playCount × durationMs / 3600000` 小时，按完整播放估算）、学习天数（按 yyyyMMdd 去重）、最近歌曲；headline 按常听歌手 ≥2「A与B」/ 1 个「A精选」/ 风格「X精选」/ 今日推荐；subtitle「常听歌手 A」 |
| 风格估算 | `inferDailyStyle(title, artist, album)`：关键词表按 说唱→电子→摇滚→民谣→古风→ACG→爵士→古典→轻音乐→R&B→流行 顺序返回首个命中，未命中返回 null；**不是音频声学识别** |
| 推荐生成 | `generateDailyPicks(candidates, history, prefs, dayKey, avoidKeys, nowMs)`：过滤无源/空标题/不推荐歌手/不推荐曲目/不推荐风格；`explore = 未听过且歌手不在常听歌手集合`；常听歌手集合取历史播放次数 ≥2 的前 5 位；探索分 `100 + 喜欢风格 45 + 近 30 天新增 25 + 收藏 5`；主推荐分 `50 + 常听歌手(120+次数×12) + 收藏 80 + 喜欢风格 65 + 播放次数(25+次数×5) + 最近歌手 35 + 近 30 天新增 15 + 历史来源 5`；理由按「常听歌手 / 重温收藏 / 偏好风格 / 热门推荐 / 新歌推荐 / 与《X》相似 / 适合时段 / 探索 X / 探索新歌手」分支；**主推荐池先取（数量 - 探索目标），探索池补足探索目标**，不足时按总分回填；`avoidKeys` 在各自池中先未避开的、后上一批的；结果按 key 去重 |
| 稳定排序 | `stableDailyHash`：31 乘加 + `and 0x7FFFFFFF`；`dailyDayKey` 用 `yyyyMMdd`；同分按 `"$dayKey|$refreshSalt|$key"` 哈希、再按 key 排序 |
| 辅助格式 | `formatDailyHours` / `formatDailyHoursValue` / `formatDailyReasonArtist/Explore/Style/Scene/Similar` / `formatDailyDislikeStyle` / `formatDailyLastRecognized` / `normalizeDailyName` / `normDailyTrack` |

离线核对：`MusicDailyPicks.kt` 无 `java.net` / `HttpURLConnection` / `okhttp` 等网络导入或调用，仅使用 `android.content.Context`、`org.json` 与 `java.text/date/util`。

### 2. 新增 `media/MusicDailyScreen.kt`（951 行）

- `MusicDailyHomeBanner(onOpen)`：发现页入口卡片，读 `MusicDailyStore.load(context).enabled`，`DisposableEffect` + `LifecycleEventObserver` 在 ON_RESUME 刷新；关闭「在首页显示」后不渲染；卡片文案「每日推荐 / 依据收听偏好挑选 · 本地口味画像」。
- `MusicDailyScreen(navController, container)`：
  - 状态：prefs / history / favorites / library / libraryLoaded / permissionGranted / message / showClearConfirm / recognizing / recognizedSummary；`reloadLibrary()` 调 `scanAudioLibrary`；权限用 `rememberLauncherForActivityResult(RequestPermission)`，Android 13+ 请求 `READ_MEDIA_AUDIO`，旧系统请求 `READ_EXTERNAL_STORAGE`；ON_RESUME 重载历史/收藏/偏好/曲库。
  - 计算：`taste = buildDailyTaste(...)`、`candidates = buildDailyCandidates(...)`、`picks = generateDailyPicks(..., avoidKeys = prefs.lastKeys)`；所有偏好更新经 `updatePrefs` 清洗并落盘；`refreshPicks` 把当前 picks keys 存入 `lastKeys`、`refreshSalt + 1`；`toggleStyle` 三态循环；`dislikeTrack / dislikeArtist / dislikeStyle` 写入不推荐并提示「已更新推荐偏好」；`removeBlockedArtist` 移除不推荐歌手；`clearLearning` 依次 `PlayHistory.clear` + `MusicDailyStore.reset(keepEnabled)` 并提示「已清除听歌记录」；`runStyleRecognition` 扫描本地曲库统计关键词风格，更新 `lastRecognizedAt / lastRecognizedCount`，反馈识别完成 / 没有可识别的新歌曲 / 识别失败。
  - 播放：本地歌曲按 `picks.filter { uri.isNotBlank() }` 组成 `QueueSong` 队列，`container.media.setQueue(queue, index)` + `play()` 后进入播放页；无 uri 但有 `onlineSong` 的收藏按单曲走 `MusicPlaybackController.startSong(...)` 取链，失败提示「无法获取《…》的播放地址，请检查网络后重试」。
  - 界面：`QfTopAppBarBack(title = "每日推荐", subtitle = "本地口味画像 · 不联网")` + 刷新按钮；消息横幅；hero 卡（标题、headline、subtitle、首数/场景/估算时长标签、「播放每日推荐」「换一批」、无历史提示）；空态（未授权显示「授权读取本地音乐」，否则「暂无推荐」+ 换一批）；`DailyPickRow`（点击播放、理由 chip、风格、更多菜单：不想听这首 / 不再推荐该歌手 / 不再推荐某风格）；口味画像卡（常听歌手 / 偏好风格 / 收听次数 / 收听时长（按完整播放估算）/ 收听时段 / 学习轮次 / 完播率（暂未记录）/ 不推荐的歌手与移除 chips）；风格偏好卡（说明按关键词估算不做音频声学识别、11 个三态风格 chips、上次识别时间与数量、立即识别、识别摘要、未授权提示）；推荐设置卡（首页显示 Switch、每日数量、探索比例、推荐来源四行：本地曲库 / 收藏 / 最近播放 / 在线插件「已停用的插件（本期仅使用本地曲库、收藏与最近播放）」、清除入口）；清除 AlertDialog 二次确认（说明会清空最近播放与每日推荐偏好，保留收藏和本地音乐文件）。
- 复用现有共享组件与图标：`QfTopAppBarBack`、`QfFilterChip`、`QfTextButton`、`MusicVoyagePrimaryButton`、`MusicVoyageEmptyState`、`musicUiAccent/Ink/Muted/Card/Line/DisplayFamily`、`LocalThemeDark`、`Icons.Default.AutoAwesome/Refresh/MoreVert/PlayArrow`、`Icons.AutoMirrored.Filled.KeyboardArrowRight`；未新增依赖/图标库。
- 生命周期导入使用项目一致的 `androidx.lifecycle.compose.LocalLifecycleOwner`（静态核对时修正，见报告「静态核对发现与修正」）。

### 3. 接线与公告

- `ui/QfRoutes.kt`：新增 `const val MUSIC_DAILY = "music_daily"`。
- `ui/MainScreen.kt`：在 `MUSIC_HISTORY` 路由后注册 `composable(QfRoutes.MUSIC_DAILY) { MaterialTheme(colorScheme = musicColorScheme(LocalThemeDark.current)) { MusicDailyScreen(navController, appContainer) } }`。
- `media/MusicMineScreen.kt`：导入 `Icons.Default.AutoAwesome`；「你的音乐」条目首位新增 `MusicVoyageEntry("每日推荐", "依据收听偏好挑选今日歌曲", ...) { navigate(QfRoutes.MUSIC_DAILY) }`。
- `media/MusicDiscoverScreen.kt`：推荐频道 `channel == 0` 在 `MusicRecognizeBanner` 之后、在线推荐货架之前插入 `MusicDailyHomeBanner(onOpen = { navController.navigate(QfRoutes.MUSIC_DAILY) })`。
- `core/AppVersion.kt`：新增并置顶 R86 公告（id `v2_6_music_daily_picks_r86_2026_12_25`，标题「2.6 增强：音乐每日推荐（本地口味画像）」），版本仍 2.6 / 26。
- `ui/screens/OpenSourceScreen.kt`：置顶 R86 分组「R86 Voyage 1.1.5 音乐每日推荐」，声明仅作功能参考、自有实现、不联网、不接 MusicFree、不做声学识别。
- `README.md`：标题改 R86，新增 R86 增强说明与详细变更索引。
- 工具中心：未新增工具（`ToolsScreen.kt` 未改，`ToolItem(` 计数仍 125）；`app/build.gradle.kts` 未改；`AndroidManifest.xml` 未改（复用既有 `READ_MEDIA_AUDIO` 与 `READ_EXTERNAL_STORAGE maxSdk 32`）。

## 三、修改与新增文件

| 文件 | 变更 |
|---|---|
| `app/src/main/java/com/toolbox/allinone/media/MusicDailyPicks.kt` | 新增（647 行）：文案、偏好存储、候选合并、口味画像、风格估算、每日推荐生成 |
| `app/src/main/java/com/toolbox/allinone/media/MusicDailyScreen.kt` | 新增（951 行）：每日推荐页、首页横幅、口味画像、风格三态、反馈菜单、清除确认、播放接线 |
| `app/src/main/java/com/toolbox/allinone/ui/QfRoutes.kt` | 新增 `MUSIC_DAILY = "music_daily"` |
| `app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt` | 注册 `MUSIC_DAILY -> MusicDailyScreen`（音乐配色） |
| `app/src/main/java/com/toolbox/allinone/media/MusicMineScreen.kt` | 「你的音乐」新增「每日推荐」入口 |
| `app/src/main/java/com/toolbox/allinone/media/MusicDiscoverScreen.kt` | 推荐频道新增受开关控制的 `MusicDailyHomeBanner` |
| `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt` | 新增并置顶 R86 公告 |
| `app/src/main/java/com/toolbox/allinone/ui/screens/OpenSourceScreen.kt` | 置顶 R86 参考分组 |
| `README.md` | 标题改 R86，新增 R86 说明与索引 |
| `tools/test_round316_music_daily_picks.py` | 新增（609 行）：R86 静态契约 + 文案逐字对照 + Python 镜像测试 |
| `CHANGELOG_v2.6_R86.md`、`reports/ROUND316_R86_VOYAGE_MUSIC_DAILY_PICKS_20261225.md` | 本轮变更记录与报告 |

## 四、验证

- `python3 tools/test_round316_music_daily_picks.py`：检查 R86 文件/文案逐字对照 Voyage 中文串、离线约束、偏好清洗、候选合并/画像/推荐生成 Python 镜像不变量（确定性、不推荐过滤、探索比例、换一批避让、理由模板）、页面/路由/入口/公告/开源分组/README、工具数 125、版本 2.6/26、Kotlin 括号配平、长程节点存在。
- `python3 tools/test_round315_radio_voyage.py`：R85 回归通过，确认 R86 未破坏电台/悬浮球静态契约与工具数。
- 未运行 Gradle/compile/test/assemble/打包/构建；未真机安装；未使用平台浏览器。静态核对不能替代编译与真机验收。

## 五、明确限制与非目标

- **不联网**：每日推荐完全基于本机数据，不抓取 Voyage 在线接口、不接 MusicFree 插件；设置中「在线插件」如实显示「已停用的插件」。
- **不做音频声学识别**：风格由标题/歌手/专辑关键词估算；可在页面点击「立即识别」重新统计，首次识别需读取本地音乐权限。
- **完播率**：`PlayHistory` 未记录完播率，口味画像如实显示「暂未记录」，不伪造百分比。
- **在线收藏播放**：收藏曲目无稳定直链，按单曲经 `MusicPlaybackController.startSong` 取链；失败提示检查网络。本地歌曲按本地队列连播；混合队列不强行把在线收藏塞进本地队列。
- **未新增工具**（工具中心仍 125 项）、未新增依赖/权限/Service/资产；版本号保持 2.6 / 26；未编译/未打包/未真机。
- 【下一步建议】在获得编译授权后运行 `python3 tools/test_round316_music_daily_picks.py`、增量编译与真机验收；后续若引入完整插件体系，需单独评估权限、来源许可与播放链路。

## 六、经验与长程记录

- 经验：`/home/user/.doubao/agent_mode/workspace/experience/qingfeng-toolbox-r86-music-daily-picks.md`
- 报告：`reports/ROUND316_R86_VOYAGE_MUSIC_DAILY_PICKS_20261225.md`
- 长程：`.long-horizon/brain/` R86 任务/决策/模式/里程碑节点与 `graph-index.json`、`loop-state.json`。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R86.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R85.md -->

## CHANGELOG_v2.6_R85

# 清风工具箱 v2.6 · R85 变更记录（Voyage 1.1.5 电台 + 电台悬浮球）

日期：2026-12-24
版本：`versionName = "2.6"`、`versionCode = 26`（保持不变）
范围：接着 R84，按官方最新 **Voyage 1.1.5** 新增的 `radio_floating_ball_collapse` / `radio_floating_ball_expand` 与既有 `radio_floating_ball_open` / `radio_floating_ball_close`，新增清风自有电台模块「在线电台」并落地页面内电台悬浮球；目录使用公开 Radio Browser API，不接 Voyage 在线接口，不复制 APK 内代码或资源。

> 重要：按用户长期约束，**本轮未运行 Gradle / compile / test / assemble / 打包 / 构建**，未进行真机安装，也未使用平台浏览器。以下为源码、交互接线与文档交付；静态核对与逻辑镜像不能替代编译和真机验收。
>
> 口径说明：本轮的悬浮球是**电台页面内悬浮球**（随 `RadioScreen` 生命周期存在，离开电台页即停止并释放播放器），不是 Android 系统级悬浮窗，也不提供后台音频播放 / 通知栏控制。

## 一、背景与依据

- 事实：`/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml` 电台悬浮球四条中文串为：
  - 行 10005：`radio_floating_ball_close` = 「关闭悬浮球」（1.1.4 已有）
  - 行 10006：`radio_floating_ball_collapse` = 「收回悬浮球」（1.1.5 新增）
  - 行 10007：`radio_floating_ball_expand` = 「展开播放控制」（1.1.5 新增）
  - 行 10008：`radio_floating_ball_open` = 「打开播放器」（1.1.4 已有）
- 事实：1.1.5 对 1.1.4 的中文字符串全量 diff 新增 17 条；截至 R84 已处理 16 条（R81 歌词 4、R82 音乐悬浮球 2、R83 短剧预约 3 + 修改 1、R84 视频小窗 5），本次处理剩余与电台相关的 `radio_floating_ball_collapse` / `radio_floating_ball_expand`。另一条 `music_daily_plugin_off`（已停用的插件）需要完整插件体系，本轮不做。
- 事实：R84 时清风仓库没有电台页面或电台播放器（仅有零散英文 `radio` 命中歌词清洗 / 通知等）；R82 已建立音乐模块内 58dp 圆形悬浮球 + 268dp 紧凑面板与 `clampFloatingBallDrag` 夹紧实现，可作为电台悬浮球的结构参考。
- 事实：公开 Radio Browser API 经本机 Python urllib 实测可达（非 Voyage 接口）：
  - 国内热门：`https://de1.api.radio-browser.info/json/stations/search?limit=3&countrycode=CN&hidebroken=true&order=clickcount&reverse=true` 返回 CCTV-13 新闻、CNR-1 中国之声、CNR-3 音乐之声等；
  - 名称搜索：`name=中国` 返回 CNR-1 中国之声、中国之声等，`name=bbc` 返回 BBC World Service 等；
  - 字段含 `stationuuid / name / url_resolved / url / favicon / country / countrycode / language / tags / codec / bitrate / clickcount / homepage`。
- 【决策】R85 以最小可用电台模块落地 1.1.5 剩余电台悬浮球交互：新增 1 个工具「在线电台」（124 → 125），目录读取公开 Radio Browser 镜像，收藏 / 最近 / 自定义直播流仅存本机；页面内新建单一 ExoPlayer，迷你条与悬浮球共用它。不申请系统悬浮窗或新权限、不新增 Gradle 依赖、不新增资产或 Service。

## 二、实现内容

### 1. 新增 `media/RadioStations.kt`（244 行）

| 能力 | 实现 |
|---|---|
| 数据模型 | `RadioStation(id, name, streamUrl, faviconUrl, country, language, tags, codec, bitrate, homepage, isCustom)`；`metaLine`（国家/语言/标签）与 `qualityLine`（编码/码率）供卡片展示 |
| URL 校验 | `isValidRadioStreamUrl`：trim 后拒绝空串、任意空白与 `javascript:`/`ftp:` 等非流地址，只接受 `http://` / `https://` 且长度 > 8；`normalizeRadioStreamUrl` 仅做 trim |
| 目录客户端 | `RadioCatalog.search(scope, query, limit = 40)` 请求 `/json/stations/search?hidebroken=true&order=clickcount&reverse=true&limit=...`；`DOMESTIC` 追加 `countrycode=CN`，非空关键词用 `URLEncoder.encode(keyword, "UTF-8")` 追加 `name=`；`limit` 限制 1..60 |
| 镜像回退 | `apiHosts` 依次尝试 `de1.api.radio-browser.info` / `nl1.api.radio-browser.info` / `at1.api.radio-browser.info`；`HttpURLConnection` connectTimeout 8s、readTimeout 12s，非 2xx 抛错后切换下一个镜像，全部失败抛出最后异常；`finally` 断开连接；协程取消异常原样抛出 |
| 响应解析 | `parseStations` 取 `url_resolved`，为空回退 `url`；再次 URL 校验；`stationuuid` 为空回退流地址；名称空回退「未命名电台」；非对象条目跳过；按 `streamUrl` 去重并最多保留 60 条 |
| 本机存储 | `RadioStationStore` 使用 SharedPreferences `qf_radio_stations_v1` 分键保存 `favorites` / `recents` / `custom`（JSON 数组），上限 100 / 30 / 50；收藏按 `id` 或 `streamUrl` 去重切换；最近收听按同条件去重后置顶；自定义电台保存前校验名称与 URL；`deleteCustom` 只移除自定义列表；解码 `runCatching` 容错并跳过非法 URL |

### 2. 新增 `media/RadioFloatingBall.kt`（295 行）

- 常量（逐字对应 1.1.5 行 10005–10008）：
  - `RADIO_FLOATING_BALL_CLOSE = "关闭悬浮球"`
  - `RADIO_FLOATING_BALL_COLLAPSE = "收回悬浮球"`
  - `RADIO_FLOATING_BALL_EXPAND = "展开播放控制"`
  - `RADIO_FLOATING_BALL_OPEN = "打开播放器"`
- 组件签名：`RadioFloatingBall(station, isPlaying, isBuffering, expanded, onExpandedChange, onToggle, onOpen, onClose, modifier)`，不持有 / 不创建播放器，仅消费来自 `RadioScreen` 的同一 ExoPlayer 状态。
- 收起态：58dp 圆形球，`semantics contentDescription = 展开播放控制`，点击展开；`pointerInput(maxLeft, maxUp, maxDown)` + `detectDragGestures` 拖动并 `change.consume()` 防穿透，复用 R82 `clampFloatingBallDrag`（`MusicFloatingBall.kt` 中 `internal` 函数，同包可见）；边界 `maxLeft = max(0, screenWidthDp - 82dp)`、`maxUp = max(0, screenHeightDp - 230dp)`、`maxDown = 96dp`；右下角角标显示播放/暂停或缓冲进度。
- 展开态：268dp 圆角面板（22dp 圆角、10dp 阴影、描边），左侧电台图标 + 电台名 + 状态（正在缓冲 / 正在播放 / 已暂停）；右上 `KeyboardArrowDown`（`contentDescription = 收回悬浮球`）折叠回圆形球；下行播放/暂停（`onToggle`）、`KeyboardArrowUp`（`contentDescription = 打开播放器`，`onOpen`）、`Close`（`contentDescription = 关闭悬浮球`，`onClose`）。
- 拖动偏移 `dragX/dragY` 用 `rememberSaveable` 保存；展开态锚定在 BottomEnd，折叠后保留之前拖动位置；动效遵循 `LocalMotionEnabled` / `LocalMotionScale`，关闭动效时零时长切换。

### 3. 新增 `media/RadioScreen.kt`（983 行）

- 页面状态：`RadioTab` 五个分段（国内 / 国际 / 收藏 / 最近 / 自定义）；`rememberSaveable` 保存 tab、关键词、已提交关键词、定时关闭分钟、悬浮球显隐与展开状态；`favorites / recents / customStations` 从 `RadioStationStore` 读取并在收藏、播放、保存、删除后同步刷新。
- 播放器：`val player = remember(context) { ExoPlayer.Builder(context).build() }`，页面内仅此一个；`DisposableEffect(player)` 注册 `Player.Listener`（`onIsPlayingChanged` / `onPlaybackStateChanged` / `onPlayerError`）并在 `onDispose` 移除监听、`player.release()`。
- 播放控制：`playStation` 对新电台 `setMediaItem(MediaItem.fromUri(...))` + `prepare()` + `playWhenReady = true`，并写入最近收听；同一电台再点走 `togglePlayback` 暂停/继续；`playbackError != null` 或 `STATE_IDLE` 时重新 prepare 重试；`closePlayer` 停止播放并清空当前电台、错误、定时关闭与悬浮球状态。
- 目录加载：`LaunchedEffect(tab, submittedQuery, refreshToken)` 仅在「国内 / 国际」调 `RadioCatalog.search`；`loading / error / remoteStations` 驱动首屏加载、空结果、失败重试与带旧数据的行内错误卡；列表支持手动刷新按钮与「重试」按钮；本地 tab 不访问网络。
- 界面：
  - 顶栏 `QfTopAppBarBack(title = "电台", subtitle = "公开电台目录 · 直播流 · 本机收藏与自定义")`，右上「添加自定义电台」；
  - 国内 / 国际 tab 显示搜索框（`OutlinedTextField`）+「搜索」按钮，搜索提交后可一键切回国内列表；
  - 分段胶囊使用 `QfFilterChip`；`LazyColumn` 列出电台卡（`NativeSurfaceCard`，点击播放，收藏星标，自定义电台带删除按钮）；当前电台高亮并显示「正在缓冲… / 正在播放 / 已暂停」；
  - 空态按 tab 区分「还没有收藏的电台」「还没有收听记录」「还没有自定义电台，点击右上角 + 添加」；错误态显示具体错误与重试；
  - 自定义电台弹窗：名称必填、直播流必须通过 `isValidRadioStreamUrl`，标签可选，保存后写入本机并跳到「自定义」；删除走二次确认弹窗；
  - 底部迷你播放条 `RadioMiniPlayer`：电台名、状态 / 错误行、定时关闭按钮（0 → 15 → 30 → 60 → 0 分钟循环，显示剩余分钟，到点 `player.pause()`）、播放/暂停、`KeyboardArrowDown`（`contentDescription = 收回悬浮球`）与关闭电台；
  - 悬浮球叠层：`AnimatedVisibility` 在 BottomEnd 渲染 `RadioFloatingBall`（`station = miniStation`、`expanded = radioFloatingExpanded`）；`onOpen` 只恢复迷你播放条，不中断播放；`onClose` 走 `closePlayer()`；
  - 返回键 `BackHandler` 顺序：悬浮球展开 → 先收回面板；悬浮球收起 → 先恢复迷你条；否则 `navController.popBackStack()` 退出电台页并释放播放器。
- 权限 / 依赖：仅使用既有 `INTERNET` 权限与既有 media3 ExoPlayer（含 HLS / DASH 模块），未新增 Gradle 依赖、Manifest 权限、Service、资产；未申请 `SYSTEM_ALERT_WINDOW`。

### 4. 接线与公告

- `ui/QfRoutes.kt`：新增 `const val TOOL_RADIO = "tool_radio"`。
- `ui/screens/ToolsScreen.kt`：`toolItems` 在「白噪音」后新增「在线电台」，分类「媒体」，徽标「Voyage」，离线标记 `false`，能力标签「Radio Browser / 直播流 / 收藏·最近 / 自定义 / 悬浮球」；工具清单从 124 增至 125（`ToolItem` 调用计数 125）。
- `ui/MainScreen.kt`：导入 `RadioScreen`，注册 `composable(QfRoutes.TOOL_RADIO) { RadioScreen(navController) }`；`tool_radio` 以 `tool_` 前缀自动命中全屏特性路由，不显示底部导航胶囊。
- `core/AppVersion.kt`：新增 R85 公告并置顶（id `v2_6_radio_voyage_r85_2026_12_24`），版本仍 2.6 / 26。
- `ui/screens/OpenSourceScreen.kt`：置顶 R85 分组，列出 Radio Browser 公开社区接口与 Voyage 1.1.5 电台悬浮球字符串参考。

## 三、修改与新增文件

| 文件 | 变更 |
|---|---|
| `app/src/main/java/com/toolbox/allinone/media/RadioStations.kt` | 新增（244 行）：电台模型、URL 校验、Radio Browser 客户端、SharedPreferences 本机存储 |
| `app/src/main/java/com/toolbox/allinone/media/RadioFloatingBall.kt` | 新增（295 行）：电台页面内悬浮球、拖拽夹紧、展开控制面板、四条文案常量 |
| `app/src/main/java/com/toolbox/allinone/media/RadioScreen.kt` | 新增（983 行）：电台五分段页、搜索、播放/暂停、定时关闭、自定义电台、迷你条与悬浮球接线 |
| `app/src/main/java/com/toolbox/allinone/ui/QfRoutes.kt` | 新增 `TOOL_RADIO = "tool_radio"` |
| `app/src/main/java/com/toolbox/allinone/ui/screens/ToolsScreen.kt` | 新增「在线电台」工具条目（124 → 125） |
| `app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt` | 导入并注册 `TOOL_RADIO -> RadioScreen` |
| `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt` | 新增并置顶 R85 公告 |
| `app/src/main/java/com/toolbox/allinone/ui/screens/OpenSourceScreen.kt` | 置顶 R85 电台 / 悬浮球参考分组 |
| `README.md` | 标题改 R85，新增 R85 增强说明与变更索引 |
| `tools/test_round315_radio_voyage.py` | 新增（313 行）：R85 静态契约 + 纯函数 / JSON 解析镜像测试 |
| `CHANGELOG_v2.6_R85.md`、`reports/ROUND315_R85_VOYAGE_RADIO_FLOATING_BALL_20261224.md` | 本轮变更记录与报告 |

未新增 Gradle 依赖、资产、权限或 Service；未新增工具以外的页面；`AndroidManifest.xml` 无需修改；未打包 Voyage 代码或资源，`THIRD_PARTY_NOTICES.md` 无需变更（仅引用公开 Radio Browser 接口，不打包上游代码）。

## 四、验证结果（静态 / 逻辑镜像 / 接口可达性，未编译）

- `python3 tools/test_round315_radio_voyage.py` 全部通过，覆盖：
  - 四条电台悬浮球文案与 Kotlin 常量逐字一致，且与 `/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml` 行 10005–10008 对照一致；
  - Radio Browser 客户端：公开镜像、`/json/stations/search`、`countrycode=CN`、URL 编码名称搜索、镜像循环回退、`url_resolved` 回退 `url`、元数据映射、URL 校验、按流去重与 60 条上限；
  - 本机存储：收藏 / 最近 / 自定义分键与 100 / 30 / 50 上限、自定义保存校验、损坏 JSON 容错与非法 URL 跳过；
  - 悬浮球：无 ExoPlayer、四条语义 / 点击描述、`detectDragGestures` + `change.consume()` + `clampFloatingBallDrag`、82 / 230 / 96dp 边界、展开/收回/打开/关闭、`rememberSaveable` 与动效开关；
  - 电台页：单一 `ExoPlayer.Builder(context).build()` + `player.release()`、Player.Listener 三个回调、播放/重试/关闭、五分段、`LaunchedEffect(tab, submittedQuery, refreshToken)`、空态与错误重试、自定义新增/删除确认、收藏持久化、迷你条收回悬浮球、悬浮球叠层、`BackHandler` 三层顺序、15/30/60 定时关闭；
  - 接线与版本：`TOOL_RADIO` 路由、工具条目可见且工具清单 125 项、MainScreen 注册与 `tool_` 全屏前缀、版本 2.6 / 26、R85 公告在 R84 前、OpenSource R85 分组在 R84 前、无 `SYSTEM_ALERT_WINDOW` / 无 `FOREGROUND_SERVICE_MEDIA_PROJECTION` / 无 RadioService / 无 radio-browser 依赖；
  - Python 镜像：URL 校验（http/https 合法，javascript/ftp/空串/含空白/`https://` 非法）；JSON 解析（空名回退、负码率归零、非法 URL 过滤、重复流去重、空 stationuuid 回退 URL）；悬浮球边界（360×800 → 278/570；320×640 → 238/410；200×180 → 118/0）与 5 组拖拽夹紧断言。
- 词法括号配平：`RadioStations.kt`、`RadioFloatingBall.kt`、`RadioScreen.kt`、`QfRoutes.kt`、`ToolsScreen.kt`、`MainScreen.kt`、`AppVersion.kt`、`OpenSourceScreen.kt` 去除字符串 / 字符 / 注释后 `()[]{}` 全部配平。
- 回归：`python3 tools/test_round314_video_floating_window.py` 仍通过（R84 公告仍在 R83 前，未被 R85 置顶破坏）。
- 接口可达性（2026-12-24 本机 Python urllib 实测）：`de1.api.radio-browser.info` 国内热门与 `name=中国` / `name=bbc` 搜索均返回真实条目；未在 App 内运行（未编译）。
- 未运行 Gradle 编译 / 打包，未新增依赖、未新增权限；未使用平台浏览器。

## 五、已知限制与风险

- **仅限电台页面内**：悬浮球随 `RadioScreen` 组合树存在；离开电台路由（返回主界面、切到其他工具或桌面）会退出悬浮球并释放播放器；没有前台服务 / 通知栏控制 / 锁屏播放 / 后台续播。
- **在线目录依赖公开社区接口**：Radio Browser 为第三方公开社区接口，国内镜像可达性、限流、条目排序与可用率不受本应用控制；失败时显示错误与重试，不伪造电台。部分电台流可能下线、地区不可达或编码不支持，播放失败时提示「播放失败：流地址不可达或已下线」，需手动重试或换台。未内置目录；无网络时无法浏览国内/国际列表（本机收藏、最近与自定义仍可查看）。
- **未抓取 / 缓存电台图标与音频**：`faviconUrl` 仅存字段，未用 Coil 加载远程台标（避免额外网络与隐私暴露）；卡片统一用 `Radio` 图标。直播流直接由 ExoPlayer 播放，不录制、不缓存音频。
- **自定义电台安全边界**：仅校验 `http://` / `https://` 与非空白，不验证内容确为音频、不解析重定向、不防 SSRF（应用已有 `usesCleartextTraffic="true"`）；用户输入的地址由用户自行确认，风险自负。删除自定义电台不会自动取消其收藏或停止当前正在播放的流。
- **返回键与顶栏返回差异**：系统返回键按「悬浮球面板 → 悬浮球 → 退出页面」逐层处理；顶栏返回箭头直接退出页面并释放播放器（不会先恢复迷你条）。文本搜索按名称字段匹配，不支持按标签 / 国家 / 语言组合筛选；无分页加载（每次最多 40 条，解析上限 60 条）。
- **悬浮球边界估算**：复用 R82 的 `screenWidthDp - 82dp`、`screenHeightDp - 230dp` 与向下 96dp 余量，未适配分屏、折叠屏、横竖屏切换或手势导航精确安全区；展开面板宽度 268dp，在极窄屏（< 300dp）可能超出可用宽度。
- **定时关闭状态不跨进程保存**：`sleepMinutes` 用 `rememberSaveable`，但 `sleepEndAt` / 剩余分钟为普通 `remember`；进程重建后不会恢复已设定的定时关闭。音乐模块与电台模块的播放器、迷你条、悬浮球互不共享；同时播放需注意音频焦点（未额外申请音频焦点管理）。
- **未编译 / 未真机**：`RadioCatalog` 的 `HttpURLConnection` 与 `org.json` 解析、`RadioScreen` 的 Compose 本地函数 / 状态回调、`AlertDialog`、`AnimatedVisibility`、`RadioFloatingBall` 的 `AnimatedContent` 与拖拽手势均仅做静态核对；静态检查不能替代增量编译与真机点击 / 滚屏 / 播放 / 拖拽验收，可能存在导入、Compose 签名或运行期网络 / 播放器问题。`music_daily_plugin_off` 与完整插件系统仍未实现。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R85.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R84.md -->

## CHANGELOG_v2.6_R84

# 清风工具箱 v2.6 · R84 变更记录（Voyage 1.1.5 视频小窗）

日期：2026-12-24
版本：`versionName = "2.6"`、`versionCode = 26`（保持不变）
范围：接着 R83，按官方最新 **Voyage 1.1.5** 新增的 `floating_window_*` 五条字符串，在清风影厅的播放页实现页面内可拖动「视频小窗」，复用影厅已有 ExoPlayer 与浏览页，不申请系统悬浮窗 / 额外画中画权限。

> 重要：按用户长期约束，**本轮未运行 Gradle / compile / test / assemble / 打包 / 构建**，未进行真机安装，也未使用平台浏览器。以下为源码、交互接线与文档交付；静态核对与逻辑镜像不能替代编译和真机验收。
>
> 口径说明：本轮的小窗是**清风影厅页面内小窗**（随 `VideoCenterScreen` 生命周期存在，离开影厅即停止并释放），不是 Android 系统级悬浮窗，也不是全局跨页面播放；它与在线影厅已有的系统画中画（`OnlineCinemaPlayerScreen` 的 `enterPictureInPictureMode`）是两个独立能力。

## 一、背景与依据

- 事实：`/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml` 行 3776–3780 新增五条中文串（1.1.4 无 `floating_window_*`）：
  - 行 3776：`floating_window_enlarge` = 「放大小窗」（英文 `Enlarge mini player`）
  - 行 3777：`floating_window_hide_controls` = 「隐藏控制」（英文 `Hide controls`）
  - 行 3778：`floating_window_restore` = 「恢复默认大小」（英文 `Restore default size`）
  - 行 3779：`floating_window_show_controls` = 「显示控制」（英文 `Show controls`）
  - 行 3780：`floating_window_video` = 「视频小窗」（英文 `Video mini player`）
- 事实：Voyage 1.1.5 解包目录仅有 `classes*.dex` 与资源，没有可直接对照的 smali / 布局；五条文案表达的是应用内视频迷你播放器的小窗放大、恢复默认大小与控件显隐。
- 事实：清风既有 `OnlineCinemaPlayerScreen.kt` 仅支持系统画中画（`supportsPictureInPicture="true"`、`FEATURE_PICTURE_IN_PICTURE` 检测与 `enterPictureInPictureMode`），没有 `SYSTEM_ALERT_WINDOW`；`VideoCenterScreen.kt` 持有 `ExoPlayer`（约 425 行创建 / `DisposableEffect` 释放）并同时承载播放页 `VideoPlayerPage` 与浏览页 `Scaffold`，是落地页面内小窗的最小改动点。
- 本轮未处理：1.1.5 的 `radio_floating_ball_*`（项目无电台模块）、`music_daily_plugin_off`（项目无插件管理 UI）；不扩展为全局悬浮窗或跨路由小窗，不申请新权限。

## 二、实现内容

### 1. 新增 `media/VideoFloatingWindow.kt`（324 行）

| 能力 | 实现 |
|---|---|
| 文案常量 | `VIDEO_FLOATING_WINDOW_TITLE = "视频小窗"`、`ENLARGE = "放大小窗"`、`RESTORE = "恢复默认大小"`、`HIDE_CONTROLS = "隐藏控制"`、`SHOW_CONTROLS = "显示控制"`，逐字对应 1.1.5 行 3776–3780 |
| 尺寸 | 默认宽 `184dp`，放大宽 `288dp`；屏幕过窄时按 `screenWidthDp - 24dp` 收紧；高度 = 标题栏 `30dp` + 16:9 画面 +（控件可见时）`38dp` 控制行 |
| 拖动边界 | 纯函数 `videoFloatingWindowBounds(screenWidthDp, screenHeightDp, windowWidthDp, windowHeightDp)` 返回 `(maxLeftDp, maxUpDp)`：`maxLeft = max(0, screenW - windowW - 24)`，`maxUp = max(0, screenH - windowH - 140)`（底部固定避让影厅胶囊底栏 92dp，向上额外预留约 48dp 给系统栏） |
| 夹紧 | 纯函数 `clampVideoFloatingWindowOffset(currentX, currentY, deltaX, deltaY, maxLeft, maxUp)` 把偏移夹在 `[-maxLeft, 0] × [-maxUp, 0]`；`LaunchedEffect(maxLeftDp, maxUpDp)` 在放大 / 恢复 / 控件显隐导致尺寸变化后重新夹紧已有偏移 |
| 播放器复用 | 接收 `player: ExoPlayer`，不创建新播放器；`AndroidView` 内 `PlayerView(viewContext)` 绑定同一播放器，`useController = false`、`resizeMode = RESIZE_MODE_FIT`、`setShowBuffering(SHOW_BUFFERING_WHEN_PLAYING)`、`keepScreenOn = true` |
| 画面点击 | 视频区域覆盖透明点击层：控件显示时点击画面隐藏控制；隐藏时画面左下角显示「显示控制」胶囊，点击恢复控制；点击画面也可从隐藏切回显示 |
| 控制面板 | 控件可见时横向可滚动一行：播放 / 暂停（直接操作同一 `player`）、放大 / 恢复默认大小、隐藏控制、返回播放页（`onRestoreFull`）；`Player.Listener.onIsPlayingChanged` 同步播放图标 |
| 标题栏 | 左侧小窗图标 + 「视频小窗」，右侧关闭按钮（`onClose`）；标题栏 `pointerInput + detectDragGestures` 拖动，`change.consume()` 防止穿透滚动；语义描述含 `视频小窗 · 当前标题` 与「拖动视频小窗」 |
| 配色与形状 | 固定深色 `0xFF0D1017`、16dp 圆角、12dp 阴影、1dp 半透明描边，不依赖影厅明暗主题，保证浮在任意浏览内容上仍清晰 |

### 2. 修改 `media/VideoCenterScreen.kt`（5124 行）

- 状态：新增 `var videoFloatingWindow by rememberSaveable { mutableStateOf(false) }`（约 383 行）；`play()` 重置 `videoFloatingWindow = false`（约 535 行），保证从列表 / 搜索 / 详情点新视频时回到全屏播放页。
- 播放页条件：`if (currentEntry != null && !videoFloatingWindow)`（约 1404 行）——小窗模式隐藏 `VideoPlayerPage`，让下方浏览 `Scaffold` 显示；`currentEntry` 保留，因此 `LaunchedEffect(currentEntry?.url, currentEntry?.sourceId)` 不会重载媒体，父级每 5 秒进度轮询与 `saveCurrentProgress` 也继续有效。
- 进入入口：
  - 普通播放页传输控制行在「下一条」后新增 48dp `IconButton`（`PictureInPictureAlt`，`contentDescription = 视频小窗`，约 4013 行）；
  - 全屏底部控制行在「选集」后新增 27dp `IconButton`（同上，点击后 `onEnterFloatingWindow(); revealFullscreenControls()`，约 3835 行）；
  - `VideoPlayerPage` 参数新增 `onEnterFloatingWindow: () -> Unit = {}`（约 3183 行）；
  - `VideoCenterScreen` 回调 `onEnterFloatingWindow = { if (isFullscreen) isFullscreen = false; videoFloatingWindow = true }`（约 1425 行），从全屏进入小窗时同时退出全屏沉浸态。
- 浏览页叠加：原 `MaterialTheme { Scaffold(...) { ... } }` 外包 `Box(Modifier.fillMaxSize())`（约 1529 行）；在 `Scaffold` 之后叠加：
  - 仅当 `videoFloatingWindow && currentEntry != null` 时渲染 `VideoFloatingWindow(entry = floatingEntry, player = player, onRestoreFull = { videoFloatingWindow = false }, onClose = { saveCurrentProgress { player.pause(); currentEntry = null; isFullscreen = false; videoFloatingWindow = false } }, modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 12.dp, bottom = 92.dp))`（约 2445–2463 行）；
  - `onRestoreFull` 只切回播放页，不改变 `currentEntry`，不重载 / 不重新 prepare；
  - `onClose` 先保存进度再暂停并清空 `currentEntry`，返回 browse 并释放小窗（播放器仍归 `VideoCenterScreen` 所有，离开影厅时由原 `DisposableEffect` 释放）。
- 返回键：`BackHandler(enabled = currentEntry != null || isFullscreen)` 改为 `when`（约 1281 行）：`isFullscreen -> isFullscreen = false`；`videoFloatingWindow -> videoFloatingWindow = false`（小窗回到普通播放页）；否则保存进度、暂停、清空 `currentEntry` 并复位两个状态。播放页内 `onBack` 同步复位 `videoFloatingWindow = false`（约 1423 行）。
- 未改动：`AndroidManifest.xml` 无新增权限 / Service、`MainScreen` 路由、`OnlineCinemaPlayerScreen` 系统画中画与短剧页 `VideoShortDramaScreen` 播放器逻辑；工具中心仍 124 项。

## 三、修改与新增文件

| 文件 | 变更 |
|---|---|
| `app/src/main/java/com/toolbox/allinone/media/VideoFloatingWindow.kt` | 新增（324 行）：影厅页面内视频小窗、拖拽边界纯函数、PlayerView 复用、放大 / 恢复、控件显隐与播放控制 |
| `app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt` | 修改：小窗状态、播放页 / 浏览页切换、两处入口、Box 叠层、返回键与关闭保存 |
| `tools/test_round314_video_floating_window.py` | 新增（148 行）：R84 静态契约 + 边界 / 夹紧纯函数 Python 镜像测试 |
| `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt` | 新增 R84 公告并置顶（版本仍 2.6 / 26） |
| `app/src/main/java/com/toolbox/allinone/ui/screens/OpenSourceScreen.kt` | 置顶 R84 Voyage 1.1.5 视频小窗字符串参考分组 |
| `README.md` | 当前版本标题改 R84，新增 R84 增强说明与变更索引 |
| `CHANGELOG_v2.6_R84.md`、`reports/ROUND314_R84_VOYAGE_VIDEO_FLOATING_WINDOW_20261224.md` | 本轮变更记录与报告 |

未新增 Gradle 依赖、资产、权限或工具（工具中心仍 124 项）；未打包 Voyage 代码 / 资源，`THIRD_PARTY_NOTICES.md` 无需变更。

## 四、验证结果（静态 / 逻辑镜像，未编译）

- 括号 / 词法配平：对 `VideoCenterScreen.kt`、`VideoFloatingWindow.kt`、`AppVersion.kt`、`OpenSourceScreen.kt` 去除字符串 / 字符 / 注释（支持 `"""`、`//`、`/* */`）后检查 `()[]{}`，全部 OK。
- `python3 tools/test_round314_video_floating_window.py` 全部通过，覆盖：
  - 五条中文文案与 Kotlin 常量逐字一致；
  - 组件复用传入 `ExoPlayer`（无 `ExoPlayer.Builder`）、`PlayerView` 关闭自带控制器、16:9 适配、缓冲提示、`onIsPlayingChanged` 监听与移除、拖拽 `consume()`、放大 / 恢复 / 隐藏 / 显示控制、返回 / 关闭回调；
  - `VideoCenterScreen` 状态、播放页条件、进入 / 关闭回调、浏览 `Box` 叠层位置、底栏避让、全屏与普通两处按钮、`play()` / 返回键复位；
  - 无 `SYSTEM_ALERT_WINDOW` / `FOREGROUND_SERVICE_MEDIA_PROJECTION` 权限；既有系统画中画声明不变；`versionName 2.6` / `versionCode 26` 未变；R84 公告在 R83 前；
  - Python 镜像纯函数：`screen 360×800` 默认宽最大左移 152dp、最大上移 488.5dp；放大宽最大左移 48dp、最大上移 430dp；`320×640` 默认宽 112 / 328.5；高度不足时 `maxUp = 0`；窄屏 `maxLeft = 0`；隐藏控制高度 133.5dp；四组越界拖拽夹紧断言全部通过。
- 未运行 Gradle 编译 / 打包，未新增依赖、未新增工具（工具中心仍 124 项）；未使用平台浏览器。

## 五、已知限制与风险

- **仅限清风影厅页面内**：小窗随 `VideoCenterScreen` 组合树存在；离开影厅路由（例如按 Home、跳转其他功能页面、切到在线影厅播放页路由）会退出小窗并释放播放器；不会悬浮在系统桌面 / 其他 App 上，也不支持跨页面后台音频续播。
- **不是系统画中画**：未使用或修改 `OnlineCinemaPlayerScreen` 的系统画中画；未给短剧竖屏页 `VideoShortDramaScreen`（独立 ExoPlayer）加小窗，因此短剧竖屏页没有此按钮。
- **PlayerView 宿主切换**：进入 / 退出小窗会销毁并重建 `PlayerView`（同一 ExoPlayer 实例保留），可能出现短暂画面黑闪 / 重新附着 Surface；未真机验证音频焦点、字幕样式（小窗使用 PlayerView 默认样式，不继承播放页字幕字号 / 背景偏好）或外挂字幕的完整呈现。
- **布局与手势**：标题栏拖动边界按 `LocalConfiguration.screenWidthDp/screenHeightDp` 与预留值 24 / 92 / 140dp 估算，未适配分屏 / 折叠屏 / 横竖屏切换后的精确安全区；普通模式控制行新增第六个 48dp 按钮，在极窄屏（< 340dp 可用宽度）可能挤压；小窗控制行使用 `horizontalScroll` 防止放大态溢出。
- **状态保存**：`videoFloatingWindow` 使用 `rememberSaveable`，进程重建后若恢复为 `true` 且 `currentEntry` 未被保存（`currentEntry` 是普通 `remember`，见源码）则小窗不显示；这不会崩溃，但不会自动恢复小窗现场。
- **未编译 / 未真机**：`PlayerView` 在 Compose `AndroidView` 复绑同一 ExoPlayer、`Surface(onClick = ...)`、`detectDragGestures`、`offset { }`、语义描述与 `Player.Listener` 均仅做静态核对；静态检查不能替代增量编译与真机点击 / 拖动 / 全屏切换验收，可能存在导入、Compose 签名或运行期 Surface 切换问题。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R84.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R83.md -->

## CHANGELOG_v2.6_R83

# 清风工具箱 v2.6 · R83 变更记录（Voyage 1.1.5 短剧预约 / 上线提醒）

日期：2026-12-24
版本：`versionName = "2.6"`、`versionCode = 26`（保持不变）
范围：接着 R82，按官方最新 **Voyage 1.1.5** 新增的短剧预约 / 上线字符串（`short_drama_release_text`、`short_drama_release_text_count`、`short_drama_releases_summary`）与既有短剧更新提醒文案，为清风影厅的短剧详情弹窗与竖屏播放页补齐「预约更新 → 本地集数增长判定上线 → 应用内提醒 / 本地通知」流程。

> 重要：按用户长期约束，**本轮未运行 Gradle / compile / test / assemble / 打包 / 构建**，未进行真机安装，也未使用平台浏览器。以下为源码、交互接线与文档交付；静态核对与逻辑镜像不能替代编译和真机验收。
>
> 口径说明：清风没有 Voyage 的短剧上映日程后端，本轮的「已上线」是**本地集数基线增长触发**：预约时记录当前单线路最大集数，后续再次打开详情 / 竖屏页看到更大集数时标记为已上线。它**不是**真实上映日期或在线接口查询结果，不能保证在用户未打开页面的情况下自动发现新剧。

## 一、背景与依据

- 事实：`/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml` 中新增三条中文串：
  - 行 10947：`short_drama_release_text` = 「已上线，去看看」
  - 行 10948：`short_drama_release_text_count` = 「已上线，共 %1$d 集」
  - 行 10949：`short_drama_releases_summary` = 「%1$d 部预约的短剧已上线」
- 事实：1.1.5 同表保留了短剧更新提醒文案（行 10950–10953）：
  - `short_drama_update_text` = 「已更新至第 %1$d 集」
  - `short_drama_updates_channel` = 「短剧更新」
  - `short_drama_updates_channel_desc` = 「追剧有新集、预约的短剧上线时提醒」（1.1.4 同键为「追剧的短剧有新集时提醒」，R83 按 1.1.5 原文）
  - `short_drama_updates_summary` = 「%1$d 部追剧已更新」
- 事实：清风现有短剧能力位于 `media/VideoCmsDetail.kt`（剧集详情弹窗）与 `media/VideoShortDramaScreen.kt`（9:16 竖屏连播页）；`VideoCenterScreen.kt` 的 `onVerticalPlay` 会把同一 `cmsSeriesTitle.ifBlank { entry.title }` 编码为 `encodedTitle`，因此两处可用同一剧名作为预约 key。
- 本轮未处理：1.1.5 的 `floating_window_*`（视频小窗，现有画中画另有体系）、`radio_floating_ball_*`（项目无电台模块）、`music_daily_plugin_off`（项目无插件管理 UI）。本轮也不新增短剧上映日期字段或在线接口。

## 二、实现内容

### 1. 新增 `media/ShortDramaReservations.kt`（281 行）

| 能力 | 实现 |
|---|---|
| 本地存储 | `SharedPreferences`（`qf_short_drama_reservations_v1`）+ JSON 数组（key `items`），最多保存 60 条，损毁 JSON 静默降级为空列表；仅存本机，不上传 |
| 预约 key | `normalizeShortDramaTitle(title)`：`trim + lowercase(Locale.ROOT) + 折叠空白`；片名做 key，同名 / 仅大小写或空白差异的剧视为同一条预约 |
| 集数基线 | `shortDramaEpisodeCount(lines)` 取所有线路中最大 `episodes.size`（不把多线路重复集数相加）；预约时存入 `episodeCount`，`latestEpisodeCount` 同步初始化 |
| 预约 / 取消 | `toggle(context, title, cover, sourceLabel, episodeCount)` 返回 `ShortDramaReservationToggle(reserved)`；取消预约时同时撤回该剧的通知 |
| 上线判定 | `checkAndMarkReleased(context, title, episodeCount)`：当前集数 ≤ 基线不动作；大于基线则更新 `episodeCount / latestEpisodeCount`，置 `released = true`、`releasedAt`，尝试发通知，返回 `ShortDramaReleaseCheck(reservation, newlyReleased)` |
| 确认提醒 | `markSeen(context, title)` 只清 `released` 并置 `notified = true`，**保留当前集数基线**，下次集数继续增长会重新触发；同时撤回该剧通知 |
| 批量确认 | `markAllSeen(context)` 一次性确认所有已上线提醒并撤回对应通知，仍保留预约与基线 |
| 查询 | `list`、`find`、`isReserved`、`released`（按 `releasedAt` 倒序）、`releasedCount` |
| 文案 | `shortDramaReleaseCountText(count)` → 「已上线，共 N 集」；`shortDramaReleasesSummaryText(count)` → 「N 部预约的短剧已上线」；`SHORT_DRAMA_RELEASE_ACTION` = 「已上线，去看看」 |
| 本地通知 | 仅 API 33+ 检查 `POST_NOTIFICATIONS` 权限；已有权限才发通知，无权限返回 false 且静默保留应用内提醒。渠道 `short_drama_updates`，名称 / 描述使用 1.1.5 原文；`NotificationCompat.Builder` 使用 `R.drawable.ic_notification`、标题「短剧更新」、正文「《标题》已上线，共 N 集」；`PendingIntent` 指向 `MainActivity`；`shortDramaNotificationId(title)` 按剧名散列到 4320–5343，避免多部剧互相覆盖；整个通知过程 `runCatching` 包裹，不因通知失败影响预约状态 |

### 2. 详情弹窗 `media/VideoCmsDetail.kt`（496 行）

- 引入 `LocalContext`、`LaunchedEffect`；`seriesEpisodeCount = remember(lines) { shortDramaEpisodeCount(lines) }`，预约基线用单线路最大集数，避免旧展示 `episodeCount = lines.sumOf { ... }` 跨线路重复计数。
- 标题 / 简介下方新增操作行：
  - 未预约：`Surface` 按钮「预约更新」+ 说明「预约后集数更新时提醒」；
  - 已预约：按钮变主题色「已预约」+ 说明「当前共 N 集，有新集时提醒」；再次点击取消预约。
- 打开弹窗时 `LaunchedEffect(entry.id, entry.url, seriesTitle, seriesEpisodeCount)` 调用 `checkAndMarkReleased`，并刷新预约状态；若当前预约 `released = true`，显示主题色横幅：
  - 左侧文案 `shortDramaReleaseCountText(latestEpisodeCount)`（「已上线，共 N 集」）；
  - 右侧 `QfTextButton`「已上线，去看看」：`markSeen` 后调用 `onPlay(selectedLine, 第一集)`；`VideoCenterScreen` 的 `onPlay` 内部会先关闭详情弹窗再播放首集。
- 预约 / 取消不改变现有线路选择、选集列表与竖屏入口。

### 3. 竖屏短剧页 `media/VideoShortDramaScreen.kt`（919 行）

- 状态：`seriesEpisodeCount`、`reservation`、`releasedReservations`、`showReleasedDialog`；进入页面 `LaunchedEffect(seriesTitle, seriesEpisodeCount)` 调用 `checkAndMarkReleased` 并刷新列表。
- 顶部操作行（关闭按钮右侧）新增胶囊按钮：「预约」/「已预约」（已预约时文字为暖橙色）；点击 `toggle` 并刷新状态。
- 顶部横幅区域（状态栏下方、关闭行下方）：
  - 当本机存在任意已上线预约时显示摘要胶囊 `N 部预约的短剧已上线`，点击打开 `AlertDialog` 列出每部已上线剧名与「已上线，共 N 集」；
  - 当前播放剧已上线时，在其下再显示「已上线，共 N 集」+ 胶囊按钮「已上线，去看看」，点击 `markSeen` 清除当前提醒（保留在竖屏页继续观看）。
- `AlertDialog` 的确认按钮「已上线，去看看」调用 `markAllSeen` 一次性确认所有已上线提醒并关闭弹窗；「关闭」只收起弹窗。
- 快进 / 快退提示条在有上线横幅时下移到 `142.dp`（无横幅仍 `64.dp`），避免与摘要胶囊重叠。

### 4. 通知行为与文案

- 通知渠道只在首次实际发通知时创建（API 26+）：`NotificationChannel(CHANNEL_ID, "短剧更新", IMPORTANCE_DEFAULT)`，description 为「追剧有新集、预约的短剧上线时提醒」。
- 预约 / 取消、确认提醒、批量确认都会调用 `NotificationManagerCompat.cancel` 撤回对应通知；通知被点击后 `autoCancel` 移除。
- 本轮**没有新增权限请求流程**：`AndroidManifest.xml` 已声明 `POST_NOTIFICATIONS`（行 33），若用户此前未授予或在系统设置中关闭，应用内横幅仍正常显示，只是不发系统通知。

## 三、修改与新增文件

| 文件 | 变更 |
|---|---|
| `app/src/main/java/com/toolbox/allinone/media/ShortDramaReservations.kt` | 新增（281 行）：本地预约、集数基线、上线判定、通知与撤回 |
| `app/src/main/java/com/toolbox/allinone/media/VideoCmsDetail.kt` | 修改（496 行）：预约按钮、说明、上线横幅与首集播放 |
| `app/src/main/java/com/toolbox/allinone/media/VideoShortDramaScreen.kt` | 修改（919 行）：顶部预约胶囊、摘要胶囊、已上线列表弹窗、当前剧横幅与提示条避让 |
| `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt` | 新增 R83 公告并置顶（版本仍 2.6 / 26） |
| `app/src/main/java/com/toolbox/allinone/ui/screens/OpenSourceScreen.kt` | 置顶 R83 Voyage 1.1.5 短剧预约 / 更新字符串参考分组 |
| `README.md` | 当前版本标题改 R83，新增 R83 增强说明与变更索引 |
| `CHANGELOG_v2.6_R83.md`、`reports/ROUND313_R83_VOYAGE_SHORT_DRAMA_RESERVATIONS_20261224.md` | 本轮变更记录与报告 |

未新增 Gradle 依赖、资产、权限或工具（工具中心仍 124 项）；未打包 Voyage 代码 / 资源，`THIRD_PARTY_NOTICES.md` 无需变更。

## 四、验证结果（静态 / 逻辑镜像，未编译）

- 括号 / 词法配平：对 `ShortDramaReservations.kt`、`VideoCmsDetail.kt`、`VideoShortDramaScreen.kt`、`AppVersion.kt`、`OpenSourceScreen.kt` 去除字符串 / 字符 / 注释（支持 `"""`、`//`、`/* */`）后检查 `()[]{}`，全部 OK。
- 接线与文案核对：`grep` 确认 `ShortDramaReservations` 在详情弹窗与竖屏页均有预约、判定、确认与列表接线；「已上线，去看看」「已上线，共 N 集」「N 部预约的短剧已上线」「短剧更新」「追剧有新集、预约的短剧上线时提醒」与 1.1.5 `strings.xml` 对应行逐字一致。
- Python 镜像核对（按源码同规则重写）：
  - `normalizeShortDramaTitle`：`trim + lowercase + 折叠空白` 2 组断言通过；
  - `shortDramaEpisodeCount`：空列表 0、多线路取最大 3 通过；
  - `shortDramaReleaseCountText / shortDramaReleasesSummaryText`：24 集 / 负数夹 0 / 2 部摘要通过；
  - 预约状态机：基线 10 时检查 10 不触发 → 检查 12 触发且基线更新 12 → 重复检查 12 不重复触发 → `markSeen` 后 `released=false` / `notified=true` → 检查 15 再次触发 → 检查 14 不回退基线，全部通过；
  - `shortDramaNotificationId`：3 个剧名均落在 4320–5343 区间。
- 未运行 Gradle 编译 / 打包，未新增依赖、未新增工具（工具中心仍 124 项）；未使用平台浏览器。

## 五、已知限制与风险

- **不是上映日程**：仅当用户在预约后再次打开该剧详情弹窗或竖屏页、且看到更大集数时才会触发「已上线」；没有后台轮询 / 推送，也没有在线接口，无法在未打开应用时发现新剧；若剧集一次更新多集只显示最新总数，不显示「已更新至第 N 集」的逐次变化。
- **基线语义**：已完结的老剧预约后不会自动变成已上线；取消再预约会把基线重置为当前集数。同名但不同年份 / 版本的短剧会命中同一条预约（仅按标准化片名字符串，不含年份 / 来源 ID）。
- **通知权限与 ID**：本轮未新增运行时权限申请，用户未授予 `POST_NOTIFICATIONS` 时只有应用内提醒；通知 ID 由剧名散列到 1024 个槽位，极端情况下不同剧可能碰撞并互相覆盖；点击通知只打开 `MainActivity`，没有深链直接跳到对应短剧。
- **无系统弹窗/后台服务**：预约记录随应用私有存储，清除应用数据会丢失；未做备份 / 云同步。
- **未编译 / 未真机**：新增 Compose 接线（`Surface(onClick = ..., border = ...)`、`AlertDialog`、`remember(playlist)`、`LaunchedEffect`、通知渠道与 `NotificationManagerCompat`）仅做静态核对；静态检查不能替代编译与真机验收，可能存在导入、主题配色、状态栏避让或通知权限等运行期问题。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R83.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R82.md -->

## CHANGELOG_v2.6_R82

# 清风工具箱 v2.6 · R82 变更记录（Voyage 1.1.5 音乐悬浮球：收回 / 展开播放控制）

日期：2026-12-24
版本：`versionName = "2.6"`、`versionCode = 26`（保持不变）
范围：接着 R81，按官方最新 **Voyage 1.1.5** 新增的音乐悬浮球字符串（`music_floating_ball_collapse`、`music_floating_ball_expand`），为清风音乐模块补齐「迷你播放条 ↔ 圆形悬浮球 ↔ 紧凑播放控制面板」的收起 / 展开交互。

> 重要：按用户长期约束，**本轮未运行 Gradle / compile / test / assembleRelease / 打包 / 构建**，未进行真机安装，也未使用平台浏览器。以下为源码、交互接线与文档交付；静态核对与逻辑镜像不能替代编译和真机验收。

## 一、背景与范围

- 事实：`/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml` 中存在新增串：
  - 行 6691：`music_floating_ball_collapse` = 「收回悬浮球」
  - 行 6693：`music_floating_ball_expand` = 「展开播放控制」
- 事实：清风没有电台模块（工程内无电台页面 / 业务），因此不处理 `radio_floating_ball_collapse` / `radio_floating_ball_expand`；也没有 `SYSTEM_ALERT_WINDOW` 自绘全局悬浮窗实现，本轮只做**音乐模块内**的悬浮球（随 `MusicHomeScreen` 生命周期存在），不申请系统悬浮窗权限。
- 事实：清风现有迷你播放器 `MediaMiniPlayer` 只在 `MusicHomeScreen` 底部展示；Voyage 主题的迷你条由 `MusicVoyageMiniPlayer` 渲染，其他主题（原生 / 液态玻璃 / iOS）走标准分支。
- 本轮目标：不新增工具、依赖、权限与资产，复用现有 `MediaPlaybackState` / `SongCoverImage` / 播放控制回调，为两种迷你播放器增加「收回悬浮球」入口，并新增可拖动圆形悬浮球与展开控制面板。

## 二、实现内容

### 1. 新增 `media/MusicFloatingBall.kt`（309 行）

| 能力 | 实现 |
|---|---|
| 圆形悬浮球 | 58dp 圆形表面 + 50dp 封面（`SongCoverImage`，25dp 圆角）+ 右下角播放/暂停小徽标；语义 / 点击标签为「展开播放控制」 |
| 展开控制面板 | 268dp 宽圆角卡片：封面、歌名、歌手 · 音质、播放/暂停、下一首、打开播放器、关闭播放条、细进度条；右上角下箭头按钮「收回悬浮球」 |
| 拖动与边界 | 折叠态用 `pointerInput + detectDragGestures` 拖动；`clampFloatingBallDrag` 负责边界：右边界固定在初始锚点，可向左、向上拖动，向下最多 96dp，小屏时边界退化为 0 |
| 位置记忆 | 折叠球拖动偏移用 `rememberSaveable` 保存，展开/收回与页面内重组不丢；展开态回到默认右下锚点，避免卡片被拖出屏幕 |
| 动效 | 折叠 / 展开用 `AnimatedContent` 淡入淡出 + 缩放，遵循 `LocalMotionEnabled` 与 `LocalMotionScale`；关闭动效时直接切换 |
| 数据来源 | 直接接收 `MediaPlaybackState` 与 `onToggle/onNext/onOpen/onClose/onExpandedChange` 回调，不新增播放器逻辑 |

### 2. 迷你播放器入口

- `media/MediaMiniPlayer.kt`：新增可选参数 `onCollapseToBall: (() -> Unit)? = null`（默认 null，不破坏既有调用）。
  - Voyage 主题：把 `onCollapse` 传给 `MusicVoyageMiniPlayer`，在下一首与关闭之间新增 26dp 图标按钮（`PictureInPictureAlt`），内容描述「收回悬浮球」。
  - 标准 / 液态玻璃 / iOS 主题：原操作行已接近满宽，不往操作行塞按钮；改为在封面右上角叠加 26dp 圆形角标（主题色底 + `PictureInPictureAlt`），语义「收回悬浮球」，不挤压歌名宽度。
- `media/MusicVoyageComponents.kt`：`MusicVoyageMiniPlayer` 新增可选参数 `onCollapse: (() -> Unit)? = null`，有回调时渲染上述按钮。

### 3. 音乐首页接线（`media/MusicHomeScreen.kt`）

- 新增 `musicFloatingBall`、`musicFloatingExpanded` 两个 `rememberSaveable` 状态；当 `hasMiniPlayer` 变为 false（关闭 / 播放清空）时自动复位。
- 抽出 `requestNext` 复用原逻辑：优先 `MusicOnlineQueueCoordinator.requestNext`，否则 `container.media.skipToNext()`；底部迷你条与悬浮球共用。
- 迷你条 `AnimatedVisibility` 改为 `hasMiniPlayer && !musicFloatingBall`；底部迷你条新增 `onCollapseToBall` 回调，点击后折叠为悬浮球。
- 新增悬浮球 `AnimatedVisibility`：位于 `Alignment.BottomEnd`，避让导航栏与底部胶囊导航（`bottom = 100dp`、`end = 16dp`），进场 / 退场使用淡入淡出 + 缩放并遵循减少动态效果。
- 悬浮球控制：`onExpandedChange` 切换展开面板；`onToggle` 调用 `container.media.toggle()`；`onNext` 复用 `requestNext`；`onOpen` 导航到 `MediaPlayerRoute.create(uri)`（`launchSingleTop`）；`onClose` 停止播放并退出悬浮球状态。
- 返回键：悬浮球展开时先收回面板；仍在悬浮球模式时先恢复迷你条；其他情况按原逻辑退出音乐模块。

## 三、修改与新增文件

| 文件 | 变更 |
|---|---|
| `app/src/main/java/com/toolbox/allinone/media/MusicFloatingBall.kt` | 新增（309 行） |
| `app/src/main/java/com/toolbox/allinone/media/MediaMiniPlayer.kt` | 新增 `onCollapseToBall` 参数；Voyage 分支传 `onCollapse`；标准分支封面角标入口 |
| `app/src/main/java/com/toolbox/allinone/media/MusicVoyageComponents.kt` | `MusicVoyageMiniPlayer` 新增 `onCollapse` 与「收回悬浮球」按钮 |
| `app/src/main/java/com/toolbox/allinone/media/MusicHomeScreen.kt` | 悬浮球状态、隐藏迷你条 / 显示悬浮球、共享 `requestNext`、返回键分层、状态复位 |
| `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt` | 新增 R82 公告并置顶（版本仍 2.6 / 26） |
| `app/src/main/java/com/toolbox/allinone/ui/screens/OpenSourceScreen.kt` | 置顶 R82 Voyage 1.1.5 音乐悬浮球字符串参考说明 |
| `README.md` | 当前版本标题与 R82 增强说明、详细变更索引 |
| `CHANGELOG_v2.6_R82.md`、`reports/ROUND312_R82_VOYAGE_MUSIC_FLOATING_BALL_20261224.md` | 本轮变更记录与报告 |

## 四、验证结果（静态 / 逻辑镜像，未编译）

- 括号 / 词法配平：`MusicFloatingBall.kt`、`MediaMiniPlayer.kt`、`MusicVoyageComponents.kt`、`MusicHomeScreen.kt` 去除字符串 / 字符 / 注释后检查 `()[]{}` 全部通过。
- 调用链核对：`MusicFloatingBall` 在 `MusicHomeScreen.kt` 有 1 处调用；`clampFloatingBallDrag` 在悬浮球拖动回调中被调用；`onCollapseToBall` 在 `MusicMiniPlayer` 签名、Voyage 传参、标准分支角标与 `MusicHomeScreen` 均接线；`onCollapse` 在 `MusicVoyageMiniPlayer` 签名与按钮处接线；「收回悬浮球」「展开播放控制」与 1.1.5 串逐字一致。
- Python 镜像核对 `clampFloatingBallDrag`：右边不出界、左 / 上边界夹紧、下拖上限 96dp、常规拖动累加、零尺寸边界退化 5 组用例全部通过。
- 未运行 Gradle 编译 / 打包，未新增依赖、未新增工具（工具中心仍 124 项）；未使用平台浏览器。

## 五、已知限制与风险

- **仅音乐模块内悬浮**：不是系统级悬浮窗，离开 `MusicHomeScreen`（进入播放器 / 其他模块）时悬浮球随组合离开，返回时依赖 `rememberSaveable` 恢复折叠状态；未实现后台跨应用悬浮。
- **未做电台**：清风没有电台模块，`radio_floating_ball_*` 两条串不适用；未声称与 Voyage 逐像素或交互细节一致。
- **标准主题角标触控面积 26dp**：为不挤压迷你条歌名宽度做成封面角标，小于 48dp 推荐触控目标，真机手感与无障碍需验收。
- **位置与尺寸未真机验证**：拖动边界基于 `LocalConfiguration.screenWidthDp/screenHeightDp` 估算，未考虑分屏、横屏、折叠屏与不同导航栏高度；展开卡片 268dp 宽在窄屏上可能需要微调。`rememberSaveable` 不覆盖进程被杀后的位置恢复。
- **未编译 / 未真机**：新增 Compose API 组合（`AnimatedContent`、`LinearProgressIndicator` lambda 重载、`semantics`、`detectDragGestures`）仅做静态核对，静态检查不能替代编译与真机验收。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R82.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R81.md -->

## CHANGELOG_v2.6_R81

# 清风工具箱 v2.6 · R81 变更记录（Voyage 1.1.5 歌词导出 / 导入校验）

日期：2026-12-24
版本：`versionName = "2.6"`、`versionCode = 26`（保持不变）
范围：接着 R80，按官方最新 **Voyage 1.1.5** 相对 1.1.4 新增的音乐歌词字符串（`music_lyrics_export`、`music_lyrics_export_empty`、`music_lyrics_exported`、`music_lyrics_import_empty`），补齐清风播放页与歌词工坊的歌词导出 / 导入校验闭环。

> 重要：按用户长期约束，**本轮未运行 Gradle / compile / test / assembleRelease / 打包 / 构建**，未进行真机安装，也未使用平台浏览器。以下为源码、交互接线与文档交付；静态核对与逻辑镜像不能替代编译和真机验收。

## 一、背景与范围

- 事实：`/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml` 中可见 1.1.5 新增串：
  - `music_lyrics_export` = 「导出歌词」
  - `music_lyrics_export_empty` = 「这首歌没有可导出的歌词」
  - `music_lyrics_exported` = 「已导出歌词」
  - `music_lyrics_import_empty` = 「这个文件里没有认出歌词」
- 事实：清风在此前版本已有本地歌词绑定（`MusicLyricBinding` + 播放页 SAF 选择 `.lrc/.qrc/.krc`），但**没有导出**，导入也未校验文件里是否真的有可识别歌词；歌词工坊（R77）只有文本输入/解析/预览，没有文件导入导出。
- 本轮目标：不新增工具与依赖，复用现有 `LyricParser.parseAny` / `LyricCodec.decodeBytes` 与 SAF 流程，补上两处歌词场景的导入导出与提示。

## 二、实现内容

### 1. 新增公共层 `media/LyricTransfer.kt`（93 行）

| 能力 | 实现 |
|---|---|
| 导出 LRC | `buildLrc(lines)`：过滤空文本行，按 `timeMs` 排序，输出 `[mm:ss.xx]台词\n`（负时间归零、换行折叠为空格）；空歌词返回空串 |
| 导入校验 | `parseImport(bytes)`：`LyricCodec.decodeBytes` 解码 QRC/KRC/XML/编码后，用 `LyricParser.parseAny` 确认至少识别出一行；否则 `ok=false` |
| SAF 读取 | `readImport(context, uri)`：IO 线程读取并校验，异常/空文件返回 `ok=false`，不抛出到 UI |
| SAF 写入 | `writeExport(context, uri, lrc)`：IO 线程以 `wt` 打开输出流写 UTF-8；空文本或写入异常返回 `false` |
| 安全文件名 | `suggestedFileName(title, fallback)`：替换 `\ / : * ? " < > |` 与换行/制表符为 `_`，去首尾点/空格，最长 48 字符，空标题回退 `lyrics.lrc` |
| 提示文案 | `EXPORT_EMPTY`、`EXPORTED`、`EXPORT_FAILED`、`IMPORT_EMPTY`、`IMPORTED` 集中管理，与 Voyage 1.1.5 新增串对齐 |

### 2. 播放页歌词页（`media/MediaPlayerScreen.kt`）

- 新增「导出歌词」入口：有歌词时显示于歌词偏移行下方；无歌词空态也保留入口，点击时提示「这首歌没有可导出的歌词」。
- 点击导出：`LyricTransfer.buildLrc(lyrics)` → 通过 `ActivityResultContracts.CreateDocument("text/plain")` 选择保存位置，默认文件名 `LyricTransfer.suggestedFileName(state.title)` → 写入成功后 Toast「已导出歌词」，失败提示「导出歌词失败，请检查保存位置」。
- 本地歌词绑定升级：SAF 选文件后先在 IO 线程 `LyricTransfer.readImport` 校验；无法识别时 Toast「这个文件里没有认出歌词」且**不绑定、不覆盖**原有歌词；通过后才 `takePersistableUriPermission`、`MusicLyricBinding.bind`、触发歌词重载并 Toast「已导入歌词」。

### 3. 歌词工坊（`media/LyricsStudioScreen.kt`）

- 新增「导入歌词」：SAF 选择文本/任意文件 → `LyricTransfer.readImport` 解码并校验；失败显示错误条「这个文件里没有认出歌词」；成功回填文本、清除旧预览、提示「已导入歌词（N 行）」并自动解析预览。
- 新增「导出歌词」：把当前输入框文本经 SAF 保存为 `.lrc`；空输入提示「这首歌没有可导出的歌词」；写入成功/失败在页面提示条显示「已导出歌词」/「导出歌词失败，请检查保存位置」。
- `parse(text)` 改为显式传入文本，方便导入后立即解析同一份内容；编辑输入时清除旧提示。

## 三、修改与新增文件

| 文件 | 变更 |
|---|---|
| `app/src/main/java/com/toolbox/allinone/media/LyricTransfer.kt` | 新增（93 行） |
| `app/src/main/java/com/toolbox/allinone/media/MediaPlayerScreen.kt` | 歌词页新增导出、导入校验/提示与 `Toast` 导入 |
| `app/src/main/java/com/toolbox/allinone/media/LyricsStudioScreen.kt` | 新增 SAF 导入/导出按钮、自动解析、错误/成功提示 |
| `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt` | 新增 R81 公告并置顶（版本仍 2.6 / 26） |
| `app/src/main/java/com/toolbox/allinone/ui/screens/OpenSourceScreen.kt` | 置顶 R81 Voyage 1.1.5 歌词字符串参考说明 |
| `README.md` | 当前版本标题与 R81 增强说明、详细变更索引 |
| `CHANGELOG_v2.6_R81.md`、`reports/ROUND311_R81_VOYAGE_LYRICS_TRANSFER_20261224.md` | 本轮变更记录与报告 |

## 四、验证结果（静态/逻辑镜像，未编译）

- 括号/词法配平检查：`LyricTransfer.kt`、`MediaPlayerScreen.kt`（3,950 行）、`LyricsStudioScreen.kt`（265 行）均通过。
- 调用链核对：`LyricTransfer` 的 `buildLrc/readImport/writeExport/suggestedFileName` 在播放页与歌词工坊均有调用；文案常量与 Voyage 1.1.5 四个新增串逐字一致。
- Python 镜像核对 LRC 生成逻辑：空列表/纯空白返回空串；时间戳格式 `[mm:ss.xx]`；空白行过滤；负时间归零；换行折叠；安全文件名替换非法字符、空标题回退 `lyrics.lrc`、超长截断 48 字符。
- 未运行 Gradle 编译/打包、未真机验证；未新增依赖、未新增工具（工具中心仍 124 项）。

## 五、已知限制与风险

- 导出为**行级 LRC**：不保留 YRC/QRC/KRC 的逐字时间、译文与罗马音；重新导入后按普通 LRC 行播放。
- 导入校验依赖 `LyricParser.parseAny` 的可识别格式；纯文本无时间戳、损坏的加密文件会按「这个文件里没有认出歌词」拒绝。
- SAF 保存 MIME 为 `text/plain`，少数文件提供方可能按自身规则处理 `.lrc` 扩展名，需要真机确认；写入模式 `wt` 在极端第三方 Provider 上可能需要回退为默认 `w`。
- 未真机实测 Toast/提示条、空态按钮新增行的排版与安全区；静态检查不能替代编译与真机验收。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R81.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R80.md -->

## CHANGELOG_v2.6_R80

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

<!-- CHANGELOG_END:CHANGELOG_v2.6_R80.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R79.md -->

## CHANGELOG_v2.6_R79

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

<!-- CHANGELOG_END:CHANGELOG_v2.6_R79.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R78.md -->

## CHANGELOG_v2.6_R78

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

<!-- CHANGELOG_END:CHANGELOG_v2.6_R78.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R77.md -->

## CHANGELOG_v2.6_R77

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

<!-- CHANGELOG_END:CHANGELOG_v2.6_R77.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R76.md -->

## CHANGELOG_v2.6_R76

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

<!-- CHANGELOG_END:CHANGELOG_v2.6_R76.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R75.md -->

## CHANGELOG_v2.6_R75

# 清风工具箱 v2.6 · R75 变更日志（2026-12-23）

版本基线：**versionName 2.6 / versionCode 26 保持不变**。本轮落地 Voyage 开源候选清单 **#20、#21、#26、#27、#28、#29、#30、#31、#32**。

## 新增工具（工具中心 89 → 93）

### 1. 离线词典（#20，ECDICT / chinese-xinhua / chinese-dictionary，MIT）
- 数据资产：`app/src/main/assets/dict/offline_dict.db.gz`（26.7MB gz / 54.1MB raw），SQLite 表：
  - `en` 38,243 条（word / phonetic / translation / definition / tag / exchange）
  - `hanzi` 14,810 条（pinyin / radicals / strokes / explanation / more）
  - `ci` 304,228 条词语（word 主键 / pinyin / explanation，来源 chinese-dictionary word.json）
  - `idiom` 30,895 条（pinyin / explanation / example / derivation）
  - `xiehouyu` 14,031 条（riddle / answer，原始 14,032 去重）
- `texttools/DictionaryRepository.kt`：首次使用把 gzip 解压到 `filesDir/dict/offline_dict.db`（带 `r75-2` 版本标记，升级自动重解压），`SQLiteDatabase` 只读查询；提供 `stats()`、`search(query, mode)`、`findHanzi(char)`。
- `texttools/DictionaryScreen.kt`：搜索框 + 全部/英汉/汉字/词语/成语/歇后语分类筛选 + 示例词条 + 分节结果卡片；长释义可展开/收起；底部标注数据来源与许可。
- 说明：用户输入按前缀/包含匹配；英文忽略大小写优先精确，歇后语按谜面与答案双向匹配。

### 2. 汉字笔顺（#21，hanzi-writer-data，Arphic Public License）
- 数据资产：`app/src/main/assets/hanzi/strokes_3500.zip`（4.6MB，3500 个常用字 JSON，格式 `strokes` + `medians`）。
- `texttools/HanziStrokeRepository.kt`：从 assets 复制 zip 后按字读取；非常用字从 `raw.githubusercontent.com/chanind/hanzi-writer-data/master/data/{字}.json` 按需拉取并缓存到 `filesDir/hanzi/extra`。
- `texttools/HanziStrokeScreen.kt`：Canvas 米字格 + 按 median 中线用 PathMeasure 生长当前笔画（红色笔迹）+ 已完成笔画墨色 + 未写笔画淡墨；支持上一笔 / 下一笔 / 重播与 0.5× / 1× / 1.5× 速度；联动离线词典显示拼音、部首、笔画数与释义。

### 3. 编码配方（#26，参考 gchq/CyberChef Apache-2.0）
- `texttools/CyberRecipeEngine.kt`：Kotlin 原生实现 28 个算子，分四类：
  - 编码：Base64 编/解、Base64URL 编/解、Base32 编/解、URL 编/解、Hex 编/解、摩斯电码编/解
  - 经典密码：ROT13、凯撒位移（参数）、异或 Hex 输出（参数为文本密钥）
  - 哈希：MD5、SHA-1、SHA-256、SHA-512、HMAC-SHA256（参数为密钥）
  - 文本：转大写、转小写、反转、去空白、行去重、行排序、JSON 格式化/压缩、JWT 解码（Header/Payload 美化，不验签）
- `texttools/CyberRecipeScreen.kt`：8 套快速配方、算子分类添加、配方步骤上移/下移/删除/参数编辑、自动实时运行、分步结果预览、最终结果等宽可选文本、复制到剪贴板、结果填回输入；出错时定位到失败步骤并保留失败前结果。
- 说明：不内嵌 CyberChef 的 JS 运行时/WebView；算法为 Kotlin 重写实现。

### 4. 局域网发现（#30，JmDNS 3.6.3，Apache-2.0）
- `network/NetworkDiscoveryScreen.kt`：获取 `WifiManager.MulticastLock`，选择本机站点本地 IPv4 地址创建 `JmDNS`；注册本机 `_qingfeng._tcp.local.` 快传服务（TCP 端口取 `DirectProtocol.TCP_PORT`）；浏览 `_services._dns-sd._udp` 与 HTTP / HTTPS / SMB / AirPlay / Google Cast / 打印机 / 清风快传类型。
- 列表卡片显示服务名、中文类型说明、类型标识、IPv4 地址、端口、主机与 TXT 属性；支持开始/停止/重新扫描，显示本机 IP 与广播名称；离开页面自动注销、关闭 JmDNS 并释放组播锁。

## UI / 系统 / 权限增强

### #27 backdrop 1.0.6（io.github.kyant0:backdrop，Apache-2.0）
- `ui/MainScreen.kt`：`rememberLayerBackdrop()` 创建内容层；玻璃胶囊导航显示期间 NavHost 同时登记 `hazeSource`（兼容回退）与 `layerBackdrop(qfGlassBackdrop)`，并传给 `LiquidCapsuleNav(backdrop=...)`。
- `ui/LiquidCapsuleNav.kt`：新增可选参数 `backdrop: LayerBackdrop?`；`glassChrome` 且支持模糊时走 `Modifier.drawBackdrop(shape={shape}, effects={blur(dp→px)}, highlight={Highlight.Default}, onDrawSurface={薄半透明玻璃渐变})`，移除该情况下不透明底色；保留 Haze 作为无 backdrop/无 RenderEffect 设备回退；原液态高光/选中胶囊镜面层继续叠加。
- 兼容性：2.0.x 需要 compileSdk 37 + AGP 9.1，本工程 compileSdk 36 / AGP 8.13.2，因此选 **1.0.6**（minCompileSdk=36，依赖 Compose 1.10.3，工程 BOM 2026.06.01 提供 1.11.4 向上兼容）。

### #28 Miuix squircle 0.9.3（top.yukonga.miuix.kmp，Apache-2.0）
- 0.9.5-beta04/rc06 需要 Kotlin 2.4.21+/Compose 1.13 + compileSdk 37；选 **0.9.3**（Kotlin 2.4.0、Compose 1.11.1），下载上游 AAR 后仅把 `aar-metadata.properties` 的 `minCompileSdk` 由 37 改为 29 放入 `app/libs/miuix-shader-0.9.3-qf.aar`、`app/libs/miuix-squircle-0.9.3-qf.aar`（沿用 R74 androidwm 做法，类代码未修改）。
- `ui/screens/ToolsScreen.kt` 的 `ToolCard`：`NativeSurfaceCard` 改为 `Box + qfClickable + squircleSurface(色=surface, 圆角=24dp) + squircleBorder(1dp, outlineVariant 35%, 24dp)`；无 RuntimeShader 的 Android 12 以下由库自动回退 `RoundedCornerShape`。

### #29 XXPermissions 28.3（com.github.getActivity:XXPermissions，Apache-2.0）
- `core/permission/PermissionGate.kt`：移除 `RequestMultiplePermissions` launcher，改为 `XXPermissions.with(activity/context).permissions(mapped).request(OnPermissionCallback)`；`xxPermissionFor()` 把 `PermissionCenter` 的 8 个 Manifest 权限字符串映射到 `PermissionLists` 的 `IPermission`（相机、录音、读媒体音频、读外部存储、通知、活动识别、精确/粗略定位）。
- 回调中使用 `XXPermissions.isDoNotAskAgainPermissions(activity, deniedList)` 与既有 `PermissionCenter.isPermanentlyDenied` 联合判断永久拒绝；首次进入自动请求、拒绝后弹说明、永久拒绝跳系统设置的流程保持不变；精确闹钟/全屏提醒/全量文件/安装未知应用等特殊设置步骤继续串联。
- 对话框说明文案统一为 XXPermissions 请求路径。

### #31 Flinger 2.1.0（com.github.iamjosephmj:flinger，MIT）
- Gradle 排除 `androidx.appcompat:appcompat`、`com.google.android.material:material` 传递依赖。
- `ToolsScreen` 工具列表与 `MemoScreen` 备忘列表的 `LazyColumn` 设置 `flingBehavior = FlingPresets.smooth()`。

### #32 multiplatform-markdown-renderer 0.40.2（com.mikepenz，Apache-2.0）
- 0.43+/0.46 需要 compileSdk 37，选 **0.40.2**（minCompileSdk=36，Kotlin 2.3.20 元数据可被 2.4.21 读取）。
- `ui/screens/MemoScreen.kt` 的 `MarkdownPreview`：由 commonmark + `AndroidView(TextView)` + `HtmlCompat` 替换为 `com.mikepenz.markdown.m3.Markdown(content, modifier)` 原生 Compose 渲染；跟随 M3 配色/字体，支持标题、列表、表格、代码块、引用、复选框等；移除 `LocalMemoImageGetter` HTML 图片中转。

## 路由与入口
- `ui/QfRoutes.kt` 新增：`TOOL_DICTIONARY`、`TOOL_HANZI_STROKES`、`TOOL_CYBER_RECIPE`、`TOOL_NETWORK_DISCOVERY`。
- `ui/MainScreen.kt` 注册 4 个 `composable`；`MainActivity.sanitizeRoute()` 白名单加入 4 个路由。
- `ui/screens/ToolsScreen.kt` 新增 4 个 `ToolItem`（3 个「文本」+ 1 个「网络」新分类）；工具数 89 → 93。
- `core/AppVersion.kt` 新增置顶公告 `v2_6_upstream_port_r75_dictionary_hanzi_cyberchef_glass_2026_12_23`；版本号仍 2.6 / 26。

## 新增资产与许可
- `app/src/main/assets/dict/offline_dict.db.gz`、`README.txt`
- `app/src/main/assets/hanzi/strokes_3500.zip`
- `licenses/` 与 `app/src/main/assets/licenses/`：`ECDICT_MIT.txt`、`CHINESE_XINHUA_MIT.txt`、`CHINESE_DICTIONARY_MIT.txt`、`ARPHIC_PUBLIC_LICENSE.txt`、`CYBERCHEF_APACHE-2.0.txt`、`BACKDROP_APACHE-2.0.txt`、`MIUIX_APACHE-2.0.txt`、`XXPERMISSIONS_APACHE-2.0.txt`、`JMDNS_APACHE-2.0.txt`、`FLINGER_MIT.txt`、`MARKDOWN_RENDERER_APACHE-2.0.txt`。

## 构建兼容性与已知边界
- compileSdk 36 / targetSdk 35 / minSdk 29、AGP 8.13.2、Kotlin 2.4.21、Compose BOM 2026.06.01 均未升级。
- 首次打开离线词典会解压约 27MB 到应用私有目录（预期 1–3 秒，取决于存储速度），APK 体积增加约 18MB（压缩资产）。
- 汉字笔顺内置 3500 常用字；非常用字需要网络从 GitHub 拉取，离线时仅支持内置字。
- 局域网发现受 Wi-Fi 组播、路由器 AP 隔离影响；未连接 Wi-Fi 时可能只能看到本机广播。
- backdrop 真模糊依赖 GPU RenderEffect；低端机/无 RenderEffect 时自动走 Haze 或纯色玻璃回退。
- Miuix 超椭圆在 Android 12 以下自动回退圆角矩形。
- 未做真机运行验证；全部结论来自串行编译与 APK 静态校验。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R75.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R74.md -->

## CHANGELOG_v2.6_R74

# 清风工具箱 v2.6 · R74 变更记录（2026-12-23）

> 版本号仍为 **2.6 / versionCode 26**，不递增。本轮继续按 ImageToolbox / Voyage 开源清单推进：直接移植拼图库 `lib/collages` 与 `feature/watermarking` 参数模型，使用工程现有 FFmpeg `ebur128` 滤镜补齐 Voyage #14 独立响度计。

## 一、ImageToolbox 上游源码直移（Apache-2.0）

上游本地路径：`/home/user/qf_upstream_r69/ImageToolbox`；沿用 `licenses/ImageToolbox-Apache-2.0.txt` 与 `app/src/main/assets/licenses/IMAGETOOLBOX_APACHE-2.0.txt` 许可副本。

### 1. 模板拼图（工具中心 → 设计）· `lib/collages` 全套直移
- 复制上游 `lib/collages/src/main/java/com/t8rin/collages/**`（49 个 Kotlin 源文件，保持 `com.t8rin.collages` 包名与全部版权头）：布局目录解析/缓存（`CollageLayoutStore`、`CollageLayoutParser`、`CollageCatalogReader`）、5000+ 模板、布局定义/槽位/遮罩/过渡模型、几何与手势（`FramePhotoLayout`、`FrameImageView`、`MultiTouchHandler`、`CollageTouchDispatcher`、句柄系统）与 `Collage` / `CollageTypeSelection` Compose 入口均原样保留。
- 资源按上游 `PackCollagesTask` 的格式复现：把仓库内 `layouts.xz`（40MB 解压 JSON 目录）重新打包为 `app/src/main/assets/collages/layouts_1.xz`、`layouts_2.xz`、`layouts_3.xz`、`layouts_4.xz`、`layouts_5.xz`、`layouts_10.xz`、`layouts_100.xz`（共约 4.5MB），并逐组校验模板数与上游 `CollageLayoutStore.counts` 完全一致（1:318、2:452 … 100 组）。
- 适配层（仅 3 个文件）：
  - `config/CollageConstants.kt`：去掉 coil3 `ImageRequest` 依赖，保留 `MAX_IMAGE_COUNT=100` 与 Application 上下文持有；`ToolboxApp.onCreate()` 调用 `CollageConstants.init(this)`。
  - `image/ImageDecoder.kt`：coil3 解码替换为 `BitmapFactory` + 32MB `LruCache`，保留 `sourceMaxDimension` / `decodeFileToBitmap` 签名，并补 EXIF 方向校正与缓存清理。
  - `view/FrameImageView.kt`：`AppCompatImageView` 改为标准 `ImageView`，避免新增 appcompat 依赖。
- 上游 Kotlin 2.5 name-based destructuring（`val [a,b] =`、`for ([a,b] in ...)`、`mapIndexed { i, [x,y] -> }`）统一改写为位置解构，适配本工程 Kotlin 2.4.21（共 11 处，涉及 9 个文件）。
- 新页面 `media/CollageMakerScreen.kt`：2–9 张选图（超 9 张提示并截断，清空解码缓存重置画布）；`CollageTypeSelection` 按张数展示对应模板并实时显示数量；1:1 / 4:5 / 3:4 / 16:9 / 9:16 五种画布比例；5 种底色；格间距 0–24、圆角 0–48；`Collage` 预览支持单指拖动、双指缩放/旋转；点击导出后由 `FramePhotoLayout.createImage(2f)` 生成约 2× 预览尺寸的 PNG 并经 SAF 保存（`qingfeng-collage-时间戳.png`）。

### 2. 图片数字水印（工具中心 → 设计）· `feature/watermarking` + androidwm
- 原样复制上游 `domain/{WatermarkParams,HiddenWatermark,WatermarkApplier}.kt`；`WatermarkParams.kt` 仅把上游 `FontType?` 替换为 `android.graphics.Typeface? = null`，字段名与默认值不变。
- 新增 `data/QfWatermarkApplier.kt`：保留上游 `AndroidWatermarkApplier` 的 `WatermarkBuilder.create / loadWatermarkText / loadWatermarkImage / setTileMode / setBlendMode|setPorterDuffMode / setInvisibleWMListener` 与 `WatermarkDetector` 流程，以及 `drawStamp` 的位置/内边距/混合模式绘制；去掉 Hilt、`ImageGetter`、`ImageScale`、`ImageShareProvider`、`RoundedCornersTransformation`，改为直接传入 `Bitmap`；隐藏水印检测结果图片写入 `cacheDir/watermark_detect/` 并返回 `file://` 路径。
- 新依赖：`com.github.T8RIN.ImageToolboxLibs:androidwm:9.0.0`（JitPack，Apache-2.0，原生 `libWatermark.so` 覆盖 arm64-v8a / armeabi-v7a / x86_64）。上游 AAR 的 `aar-metadata.properties` 标记 `minCompileSdk=37` 且要求 core library desugaring，但类只引用 `androidx.annotation` 与 Android 基础 API；本工程 `compileSdk=36`，因此下载 AAR 后仅修改该元数据文件为 `minCompileSdk=29`、`coreLibraryDesugaringEnabled=false`，放入 `app/libs/androidwm-9.0.0-qf.aar` 并以本地 AAR 引入；不引入 JitPack 传递依赖（kotlin-stdlib / coroutines / core-ktx），不改 compileSdk/targetSdk/minSdk。许可副本 `licenses/ANDROIDWM_APACHE-2.0.txt` 与 `app/src/main/assets/licenses/ANDROIDWM_APACHE-2.0.txt`。
- 新页面 `media/WatermarkStudioScreen.kt`：
  - **文字水印**：5 种颜色、字号 0.02–0.8、透明度 5–100%、旋转 0–360°、平铺开关、非平铺时水平/垂直偏移 0–100%、6 种混合模式（正常/正片叠底/滤色/叠加/变亮/变暗）。
  - **Logo 水印**：选图载入并缩到最长边 512px，Logo 比例 5%–80%，同样支持透明度/旋转/平铺/偏移/混合模式。
  - **隐藏写入**：把文字写入像素；可切换 LSB 低位或 FFT 频域（`DigitalParams(isInvisible=true, isLSB=...)`），导出 PNG；提示有损压缩/缩放会破坏水印。
  - **隐藏检测**：对完整底图运行 `WatermarkDetector`，优先还原隐藏图片到预览，其次显示隐藏文字。
  - 选图后按完整底图（≤800 万像素）载入，预览缩到最长边 960px；参数变化 380ms 防抖自动重算预览（序号丢弃过期结果）；导出时按完整底图重算并经 SAF 保存 `qingfeng-watermark|logo|hidden-*.png`。

## 二、Voyage 清单 #14：音频响度计（EBU R128 / ITU-R BS.1770）

- 新增 `media/audio/LoudnessAnalyzer.kt`：复用工程现有 `ffmpeg-kit-full`，执行 `ffmpeg -hide_banner -nostats -i <input> -vn -filter_complex ebur128=peak=true -f null -`，解析 Summary 中的 Integrated loudness（LUFS）、Threshold（LUFS）、LRA（LU）、True peak（dBFS）；带进度回调、取消时 `FFmpegKit.cancel`、分析后删除 `audio_toolkit` 缓存副本；未新增原生库或 Gradle 依赖。
- 新页面 `media/audio/LoudnessMeterScreen.kt`：选音频后自动分析并显示进度条；结果卡显示大号 Integrated LUFS、-40…0 LUFS 刻度条、文件时长/大小；True Peak / LRA / Threshold / 文件大小四格指标；-14 LUFS（流媒体）/ -16 LUFS（播客）/ -23 LUFS（广播）目标切换与差值提示；真峰值 > -1.0 dBFS 给出转码削峰风险提示；底部展示 ebur128 原始 Summary。

## 三、接线与文档

- `QfRoutes` 新增 `TOOL_COLLAGE_MAKER` / `TOOL_WATERMARK_STUDIO` / `TOOL_LOUDNESS_METER`；`MainScreen` 注册 3 个全屏 composable；`MainActivity.sanitizeRoute()` 白名单同步；`ToolsScreen` 工具数 86 → 89。
- `AppVersion` 新增置顶公告 `v2_6_upstream_port_r74_collage_watermark_loudness_2026_12_23`；`README.md`、`THIRD_PARTY_NOTICES.md` 第三十五节、`reports/ROUND302_R73_CANDIDATE_LIST_20261223.md`（#4/#8/#14 状态）同步更新。
- 版本号保持 `2.6 / versionCode 26`，不递增。

## 四、未做与局限（如实说明）

- ImageToolbox 候选 5（多帧融合，OpenCV ORB/光流）与 6（图片拼接，OpenCV + LightGlue）仍因 OpenCV/LightGlue 依赖体积与构建成本未引入，未移植；候选 9–12 为持续项，本轮仅做与新增功能直接相关的静态检查。
- Voyage 清单中 13（Signalsmith Stretch/Linear NDK）、15（Moodist 自然音库）、17–21（YuNet/MODNet/OpenCV、LiteRT、sherpa-onnx、离线词典与笔顺大数据）、28（Miuix）、30（JmDNS 接入现有局域网发现）本轮仍未引入；26/27/29/31/32 维持既有替代或参考状态。
- 模板拼图单次限制 9 张以控制手机内存（上游目录支持到 100 张）；上游 `lib/collages` 的 `layouts_*.xz` 资源由仓库内 `layouts.xz` 按 `PackCollagesTask` 规则重新打包，未运行上游 instrumentation 测试。
- 图片水印：上游 `androidwm` AAR 以 compileSdk 37 / Java 21 字节码发布，本工程仅调整其 AAR 元数据并在 compileSdk 36 下编译打包，尚未真机实测隐藏水印在缩放/JPEG 压缩后的存活率；FFT 依赖 `libWatermark.so`，三个 ABI 由本工程现有拆分规则处理。
- 无真机/模拟器：模板拼图手势与导出耗时、隐藏水印写入/检测、响度计对长音频（>10 分钟）的耗时与解析边界均待真机验证；未运行 JVM 单测、Debug 全量编译与 layoutlib 截图。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R74.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R73.md -->

## CHANGELOG_v2.6_R73

# 清风工具箱 v2.6 · R73 变更记录（2026-12-23）

> 版本号仍为 **2.6 / versionCode 26**，不递增。本轮按用户“全部做完”的指示，完成 ImageToolbox 候选清单中可轻量直移的模块，并把 Voyage 开源清单里 4 个可直接以 Maven 库接入的工具落地；重型原生/模型/大数据项如实列在“未做与局限”里，不虚构移植。

## 一、ImageToolbox 上游源码直移（Apache-2.0）

上游本地路径：`/home/user/qf_upstream_r69/ImageToolbox`；沿用 `licenses/ImageToolbox-Apache-2.0.txt` 与 `app/src/main/assets/licenses/IMAGETOOLBOX_APACHE-2.0.txt` 许可副本。

### 1. 渐变生成器（工具中心 → 设计）
- 复制上游 `core/domain/model/GradientType.kt`、`IntegerSize.kt`、`feature/gradient-maker/domain/{GradientState,GradientMaker,GradientType,MeshGradientState}.kt`、`presentation/components/UiGradientState.kt`。
- 适配 `feature/gradient_maker/data/AndroidGradientMaker.kt`：保留线性/径向/扫描 shader 构建、网格渐变细分（cubic 插值）与 Canvas 绘制；去掉 Hilt `@Inject`/`DispatchersHolder`，改为 `internal object` 直接绘制 Bitmap；上游 Kotlin 2.5 name-based destructuring（`for ([y, element] ...)`）改写为位置解构 `(y, element)` 以适配本工程 Kotlin 2.4.21。
- 新增 `core/data/utils/QfBitmapCompat.kt` 提供 `getSuitableConfig()` 与非 HARDWARE `safeConfig`，替代上游 coil3 BitmapUtils。
- 新页面 `media/GradientMakerScreen.kt`：类型（线性/径向/扫描/网格）、起止色 `#RRGGBB`、6 套配色预设、角度 0–360°、平铺（Clamp/Repeated/Mirror）、网格 2×2–4×4 随机控制点、4 种尺寸（1024²/1920×1080/1080×1920/2048²）、最长边 480px 实时预览、PNG/JPG95 导出（SAF，`qingfeng-gradient-时间戳`）。

### 2. 马赛克拼图（工具中心 → 设计）
- 复制上游 `feature/photomosaic/domain/{AdaptiveTileLayout,PhotomosaicMaker,PhotomosaicParams,TileMatcher}.kt`；适配 `data/AndroidPhotomosaicMaker.kt`：去掉 Hilt/调度器注入，新增 `suspend fun create(target, tileImages, params, preview, onProgress)`，保留 `outputSize()`、`AdaptiveTileLayout.create`、逐格平均 Lab 色与细节匹配、颜色混合与重复距离约束、预览/输出尺寸逻辑；进度回调去掉逐块主线程切换，由页面用 Handler 回到主线程更新。
- 新页面 `media/PhotomosaicScreen.kt`：主图最长边 1600px、素材瓦片最多 20 张且每张缩到 192px 控内存；网格列数 10–100、颜色混合 0–60%、重复距离 0–10；预览/标准/高清三档（输出最长边 4096×0.22/0.5/0.85）；生成预览与导出 PNG（SAF，`qingfeng-mosaic-时间戳.png`），显示 `已处理/总格数`。

### 3. 图片堆叠（工具中心 → 设计）
- 复制上游 `feature/image-stacking/domain/{StackImage,StackingParams}.kt`，以及其依赖的 `core/domain/image/model/BlendingMode.kt`（29 种混合模式）、`core/domain/model/Position.kt`、`core/data/image/utils/{BlendingModeExt,CanvasUtils}.kt`。
- 适配 `data/AndroidImageStacker.kt`：保留逐层 `Canvas.drawBitmap`、缩放类型（None/Fill/Fit/FitWidth/FitHeight/Crop，Crop 居中裁剪）、混合模式 Paint、位置对齐与透明度；去掉 Hilt/ImageGetter/ImageScaler，改为直接接收 `uri -> Bitmap` 映射，`Scale` 用原生 `Bitmap.createScaledBitmap` + 居中裁剪实现。
- 新页面 `media/ImageStackingScreen.kt`：一次多选最多 8 张（载入后缩到最长边 1600px），按选择顺序从底层到顶层叠放；8 种混合（正常/正片叠底/滤色/叠加/变亮/变暗/差值/相加）、4 种缩放（适应/填充/居中裁剪/宽度对齐）、5 种对齐（居中/四角）、透明度 5%–100%（最底层固定 SrcOver + 100%）；输出尺寸（首图原尺寸≤2048 / 宽1080 / 方形1440 / 长边2048）；最长边 640px 自动预览、PNG 透明底导出（SAF，`qingfeng-stack-时间戳.png`）。

### 4. 快捷设置磁贴（系统通知栏）
- 参考上游 `feature/quick-tiles` 的 `QuickTile : TileService` + `startActivityAndCollapse` 结构，新增 `service/QfQuickTileService.kt`：
  - `QfOpenAppTile`（打开主界面）、`QfGradientTile`（渐变生成器）、`QfPhotomosaicTile`（马赛克拼图）、`QfImageStackingTile`（图片堆叠）。
  - Android 14+（API 34）调用 `startActivityAndCollapse(PendingIntent)`，旧版调用 `startActivityAndCollapse(Intent)`；通过 `com.toolbox.allinone.widget.ROUTE` extra 直达工具页，并在 `MainActivity.sanitizeRoute()` 白名单加入 7 个 R73 新路由。
- `AndroidManifest.xml` 注册 4 个 `TileService`（`BIND_QUICK_SETTINGS_TILE` 权限、`QS_TILE` intent-filter、`android:exported="true"`）。

## 二、Voyage 开源清单：4 个 Maven 库直用（均为 Apache-2.0）

在 `app/build.gradle.kts` 新增 4 个来自 Maven Central 的依赖；不复制上游源码，仅调用其公开 API：

### 5. 手机号解析（工具中心 → 文本）· `com.googlecode.libphonenumber:libphonenumber:9.0.46`
- 新页面 `texttools/PhoneNumberScreen.kt`：默认地区 CN/HK/TW/US/JP/GB/SG/AU 快捷选择 + 自定义两位地区码；解析失败按 `NumberParseException` 给出中文原因；结果展示有效性、E.164、国际、国内、RFC3966、归属地区与区号、号码类型（手机/固话/免费/付费/VoIP 等）、国家码、国内有效号码、该地区示例号码，全离线。

### 6. 重复规则 RRULE（工具中心 → 文本）· `org.dmfs:lib-recur:0.16.1`
- 新页面 `texttools/RecurRuleScreen.kt`：DTSTART 文本（支持 `2026-12-23 09:00` 与 `20261223T090000` 归一化）、RRULE 输入（可省 `RRULE:` 前缀）、7 套预设（每天/工作日/每周一三五/每两周周五/每月最后一天/每年生日/每季度首日）；`RecurrenceRule.iterator()` 展开 5–100 条，逐行显示 `yyyy-MM-dd HH:mm 周X`；无限规则截断并提示剩余未列。

### 7. 网页正文提取（工具中心 → 文本）· `net.dankito.readability4j:readability4j:1.0.8`
- 新页面 `texttools/ReadabilityScreen.kt`：仅允许 `http/https` URL，OkHttp（连接 15s/读取 20s，桌面 UA，HTML 上限 4MB）抓取后交给 `Readability4J(finalUrl, html).parse()`；展示标题、作者、来源域名、摘要、正文字数、HTML 大小与最终 URL；正文可选中复制（ClipboardManager）或导出 TXT（SAF，`qingfeng-article-时间戳.txt`）。

### 8. 代码高亮（工具中心 → 文本）· `dev.snipme:highlights-jvm:1.0.0`
- 新页面 `texttools/CodeHighlightScreen.kt`：Kotlin/Java/Python/JavaScript/Rust/Go/Shell 7 种语言与示例；`Highlights.Builder().code().language().theme()` 输出 `ColorHighlight`/`BoldHighlight`，映射为 Compose `AnnotatedString`；深/浅主题（darcula true/false）、12000 字符上限、等宽可选中预览。依赖排除了 `kotlinx-coroutines-core-jvm`，避免把工程的协程核心从 1.7.3 拉到 1.9.0。

## 三、接线与文档

- `QfRoutes` 新增 `TOOL_GRADIENT_MAKER` / `TOOL_PHOTOMOSAIC` / `TOOL_IMAGE_STACKING` / `TOOL_PHONE_NUMBER` / `TOOL_RECUR_RULE` / `TOOL_READABILITY` / `TOOL_CODE_HIGHLIGHT`；`MainScreen` 注册 7 个全屏 composable；`ToolsScreen` 工具数 79 → 86。
- `AppVersion` 新增置顶公告 `v2_6_upstream_port_r73_imagetoolbox_voyage_libs_2026_12_23`；README、THIRD_PARTY_NOTICES 第三十四节、ROUND302 候选状态表同步更新。
- 版本号保持 `2.6 / versionCode 26`，不递增。

## 四、未做与局限（如实说明）

- ImageToolbox 候选 4（图片水印）、8（拼图布局）已有「图片工具箱」文字水印与拼图基础能力，未再重复引入 `androidwm`/`t8rin.collages` 外部模板库；候选 5 多帧融合（OpenCV ORB/光流）、6 图片拼接（OpenCV+LightGlue）依赖重，未引入 OpenCV/LightGlue，未移植；候选 9–12 为持续项，本轮未做额外独立审查。
- Voyage 清单中 13（Signalsmith Stretch/Linear NDK）、14（libebur128 独立仪表，视频工具箱已有 FFmpeg loudnorm 选项）、15（Moodist 音库）、17（YuNet/MODNet/OpenCV 模型）、18（LiteRT）、19（sherpa-onnx）、20（ECDICT/中文词典大数据）、21（hanzi-writer-data 笔顺数据与授权核对）、30（JmDNS 接入现有局域网发现）本轮未引入；16 听歌识曲已在此前落地；22/23/24/25 本轮已落地；26 CyberChef 由既有加密/编码工具覆盖部分能力；27/28 液态玻璃已有 Haze 真模糊，未引入 backdrop/Miuix；29 XXPermissions 未引入，工程继续使用现有 PermissionCenter 与系统权限 API；31 Flinger 仅作动效参考；32 markdown-renderer 未引入，工程已有 commonmark 0.21.0。
- 无真机/模拟器：渐变/拼图/堆叠的内存与导出耗时、4 个快捷磁贴在 ColorOS/OriginOS 等系统的可用性、libphonenumber 部分地区号码判断、lib-recur 复杂规则、readability4j 真实站点兼容与编码、highlights 依赖是否与工程协程/序列化运行时冲突，均待真机验证。
- 未运行 JVM 单测、Debug 全量编译与 layoutlib 截图。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R73.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R72.md -->

## CHANGELOG_v2.6_R72

# 清风工具箱 v2.6 · R72 变更记录（2026-12-23）

> 版本号仍为 **2.6 / versionCode 26**，不递增。本轮覆盖用户选择的四个方向：继续直移 ImageToolbox 轻量模块、强化 R71 与已有工具体验、按高星开源清单补新工具、UI 动效与主题打磨。

## 新增工具

### 1. 图片对比（工具中心 → 设计）
- 逐字节复制 `T8RIN/ImageToolbox`（Apache-2.0）`feature/compare` 的 `CompareAnimationParams.kt` 与 `CompareAnimationRenderer.kt`。
- 支持分别选择原图 / 对比图（800 万像素上限）并一键交换；预览缩到最长边 ≤1600px；画布最长边 1080px。
- 手动对比：在预览图上直接拖动分界线，或用滑块精确调整 0–100%；支持左右擦除 / 上下擦除。
- 自动 A/B 动画：由上游 `CompareAnimationParams.positionAt()` 驱动（3/4/6/8 秒一个周期，缓入缓出），按 Compose 帧时钟读取位置；关闭应用动效时不创建动画并提示。
- 标签：原图右下角、对比图左上角显示可编辑标签（≤12 字），可开关；深色半透明底 + 白字，由上游渲染器绘制。
- 导出：按 `CompareAnimationParams.outputSize()` 计算 1080/2048/4096 最长边，用上游渲染器按当前分界位置渲染完整分辨率对比帧，SAF 另存 PNG 或 JPG 95%，命名 `qingfeng-compare-yyyyMMdd-HHmmss.png/.jpg`。
- 未移植：上游依赖 t8rin GifEncoder 的 `CompareAnimationEncoder.writeGif()`（不导出 GIF）。

### 2. 音频封面提取（工具中心 → 媒体）
- `AudioCoverResult.kt` 逐字节复制自 `T8RIN/ImageToolbox`（Apache-2.0）`feature/audio-cover-extractor`；`AndroidAudioCoverRetriever.kt` 保留 `MediaMetadataRetriever -> embeddedPicture ?: frameAtTime` 取图流程，去掉 Hilt/ImageGetter/ImageCompressor/ShareProvider，改为解码后写 `cacheDir/qf_audio_cover_*.png` 并返回原样 `AudioCoverResult.Success(路径)`。
- SAF 选择音频，读取内嵌封面并显示尺寸；另存无损 PNG（`qingfeng-cover-<歌名>-yyyyMMdd-HHmmss.png`）。
- 临时缓存文件在切换音频或离开页面时自动删除；无内嵌封面时给出明确提示。

### 3. EXIF 隐私清理（工具中心 → 安全）
- 基于工程已有依赖 AndroidX ExifInterface 1.4.2（Apache-2.0，无新增依赖）。
- 选图后列出品牌、型号、镜头、序列号、软件、作者、版权、方向、拍摄/数字化/修改时间、时区、光圈、快门、ISO、焦距、等效焦距、曝光补偿、白平衡、闪光灯、测光模式与 GPS 坐标/海拔/时间/方向；GPS 与设备字段标红并显示醒目提示。
- **仅清除 GPS 与设备信息**：将原文件流复制到 cacheDir 临时文件，用 `ExifInterface` 逐项 `setAttribute(tag, null)` 后 `saveAttributes()`，再流复制到用户选择的位置；保留原始压缩数据与其余 EXIF。非 JPEG 等不支持保存属性的格式会提示改用全部清除。
- **全部清除并重新编码**：`ImageStegoEngine.loadBitmap` 解码（800 万像素上限，自动按 EXIF 方向摆正）后输出 PNG 或 JPG 95%，不携带原 EXIF/XMP/IPTC 元数据。
- 原图只读不覆盖；SAF 另存 `qingfeng-exif-clean-yyyyMMdd-HHmmss.<ext>`。

## 强化 R71 新工具

- `ScreenshotFrameScreen` 与 `ImageCutScreen`：SAF 选择位置后的 PNG/JPEG 编码与写入移到 `Dispatchers.IO`，并复用 `busy` 状态在按钮与状态行显示「正在编码并写入图片…」，避免大图压缩阻塞主线程。
- 两页各新增「恢复默认」：截图套壳恢复 Aurora 渐变、自由比例、留白 12、圆角 4、阴影开（模糊 4 / 不透明度 30%）、PNG；图片切割恢复 0–100% 区间、关闭反选、PNG。
- `ImageCutScreen` 来源说明补充 Kotlin 名称解构适配说明。

## UI 动效与主题打磨

- `ToolboxTheme`：新增 `animateQfColorScheme`，强调色 / 深浅 / 主题套装切换时对 primary/onPrimary/primaryContainer/onPrimaryContainer/secondary/onSecondary/secondaryContainer/onSecondaryContainer/tertiary/onTertiary/background/onBackground/surface/onSurface/surfaceVariant/onSurfaceVariant/outline/outlineVariant/error/onError 共 20 个角色做 280ms（随动效缩放 120–420ms）颜色过渡；关闭应用动效或系统动画时直接返回目标色板，不创建动画。
- 音乐歌词页：当前歌词行的放大与透明度过渡改为 `spring(0.82, 380)` 弹簧 + 按动效缩放 180ms 的透明度过渡；`LocalMotionEnabled=false` 时使用 `snap()`，不创建动画。
- 此前已有的逐字歌词 `KaraokeWipeText`（单次排版 + 绘制阶段 clipRect 读取逐帧时钟）保持不变。

## 接线与文档

- `QfRoutes` 新增 `TOOL_IMAGE_COMPARE` / `TOOL_AUDIO_COVER` / `TOOL_EXIF_CLEAN`，`MainScreen` 注册三个全屏 composable，`ToolsScreen` 工具数由 76 增至 79（设计/媒体/安全各 1）。
- `AppVersion` 新增置顶公告 `v2_6_upstream_port_compare_audio_cover_exif_2026_12_23`；README、THIRD_PARTY_NOTICES 第三十三节同步更新；未新增 Gradle 依赖与许可证副本。

## 未做与局限

- 无真机/模拟器实测：图片对比拖动与动画流畅度、导出、GIF 未移植、音频封面在不同容器格式上的兼容性、EXIF 部分清除在 PNG/WebP/JPG 上的实际行为、主题颜色过渡与歌词弹簧观感均待真机验证。
- 未执行 JVM 单测、Debug 全量编译与 layoutlib 截图（4GB 构建机限制）。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R72.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R71.md -->

## CHANGELOG_v2.6_R71

# 清风工具箱 v2.6（R71 持续增强）更新公告记录

> 记录时间：2026-12-22（UTC+8）  
> 版本基线：**versionName 2.6 / versionCode 26（保持 2.6 不变）**  
> 主题：继续按用户要求直接移植上游源码——ImageToolbox 截图套壳与图片切割合并

## 一、截图套壳（直接移植 ImageToolbox）

- 上游：`T8RIN/ImageToolbox`（Apache-2.0，Copyright (c) 2026 T8RIN (Malik Mukhametzyanov)），`feature/screenshot-framing` 与 `core/ui` / `core/domain` 相关模型。
- **原样复制** `ScreenshotFramingBitmapRenderer.kt` 到 `app/src/main/java/com/t8rin/imagetoolbox/feature/screenshot_framing/presentation/components/`，与上游逐字节一致，保留 Apache-2.0 头。渲染函数的背景渐变、圆角 BitmapShader、阴影反选裁剪、画布比例扩展、`maxBitmapPixels` 与可用内存自适应缩放均未改写。
- 移植 `FramingBackgroundPreset.kt`：30 套渐变预设颜色与枚举名逐项来自上游 `GradientBackgroundPreset`，仅把 `@StringRes title` 改为中文 `title` 字段；`FramingAspectRatio.kt` 移植 `DomainAspectRatio` 的 `Free / Original / Custom / Numeric` 与 `value = width / height` 语义；`ScreenshotFramingParams.kt` 保留上游字段名和默认值（`padding=12`、`cornerRadius=4`、`showShadow=true`、`shadowBlur=4`、`shadowOpacity=30` 等），去掉未使用的 `outputFormat`。
- 新增 `media/ScreenshotFrameScreen.kt`：
  - 选图复用 `ImageStegoEngine.loadBitmap`（最多 800 万像素），预览最长边 ≤1000px、结果像素 ≤130 万以保持滑块流畅；保存时按原图完整分辨率重新渲染（上游默认 `maxBitmapPixels = 16,777,216f`，会按可用内存自动降采样）。
  - 30 套渐变预设 + 自定义双色 `#RRGGBB` / `#AARRGGBB`（自定义非法时禁用保存并提示）；渐变/纯色切换。
  - 画布比例：自由、原图、1:1、4:3、3:4、16:9、9:16、2:3、3:2、9:19.5（完全复用上游 `aspectRatio.value` 逻辑）。
  - 留白 0–30、圆角 0–20、阴影开关、阴影模糊 0–20、阴影不透明度 0–80%。
  - 输出 PNG 无损或 JPG 95%，`CreateDocument` 保存为 `qingfeng-frame-yyyyMMdd-HHmmss.png/.jpg`。
- 路由 `QfRoutes.TOOL_SCREENSHOT_FRAME = "tool_screenshot_frame"`；工具中心「设计」新增「截图套壳」。
- 许可证沿用 R69 的 `licenses/ImageToolbox-Apache-2.0.txt` 与 `app/src/main/assets/licenses/IMAGETOOLBOX_APACHE-2.0.txt`。

## 二、图片切割合并（直接移植 ImageToolbox）

- 上游：同上，`feature/image-cutting` 模块。
- **原样复制** `CutParams.kt` 到 `app/src/main/java/com/t8rin/imagetoolbox/image_cutting/domain/`，与上游逐字节一致。
- 移植 `AndroidImageCutter.kt` 为 `com.t8rin.imagetoolbox.image_cutting.data.AndroidImageCutter`：保留 `cutAndMerge()`、`toCutBounds()`、`cutRanges()` 与双层 `drawBitmap` 重组循环；去掉 Hilt/ImageGetter/调度器接线，改为 `object` 直接接收 `Bitmap`；`safeConfig` 替换为非 HARDWARE 位图配置回退（`HARDWARE`/空配置回退 `ARGB_8888`）；上游使用的 Kotlin 2.5 名称解构（`val [a, b] = pair`）改写为 `.first/.second` 以适配本工程 Kotlin 语言版本；并补 `outputWidth/outputHeight <= 0` 的防御性返回。
- 新增 `media/ImageCutScreen.kt`：
  - 选图复用 `ImageStegoEngine.loadBitmap`；预览最长边 ≤1100px，保存按原图完整分辨率重新计算。
  - 垂直（左右）与水平（上下）两方向起止滑块（0–100%，强制至少 2% 间距）；`PivotPair(0,1)` 时不切该方向（上游逻辑）。
  - 每个方向可切换「去除中间并拼接」（默认，`inverse=false`）或「反选：仅保留所选条带」（`inverse=true`）。
  - 快捷区间：去掉/只留中间竖条 1/3、去掉/只留中间横条 1/3、重置；双方向同时设置时按上游行列交叉重组。
  - 输出 PNG 无损或 JPG 95%，保存为 `qingfeng-cut-yyyyMMdd-HHmmss.png/.jpg`；仅回收本次新生成的中间位图，不回收/不覆盖原图。
- 路由 `QfRoutes.TOOL_IMAGE_CUT = "tool_image_cut"`；工具中心「设计」新增「图片切割合并」。

## 三、公告与文档

- `core/AppVersion.kt` 新增置顶公告 `v2_6_upstream_port_screenshot_frame_image_cut_2026_12_22`。
- `README.md` 更新为 R71；`THIRD_PARTY_NOTICES.md` 新增第三十二节，记录上游文件与适配点。
- 新增本文件与 `reports/ROUND300_R71_UPSTREAM_PORT_20261222.md`。
- 版本号保持 2.6 / versionCode 26 未变；未新增 Gradle 依赖。

## 四、验证与边界

- Release 编译、三 ABI 打包、签名与 DEX 校验见 ROUND300 报告。
- 无真机/模拟器：实时预览流畅度、滑块拖动连续渲染、完整分辨率导出耗时/内存、自定义颜色与 PNG/JPG 保存尚未真机实测；本轮未执行 JVM 单测（4GB 构建机限制）。
- 截图套壳实时预览每次滑块变化都会重绘（最长边 1000px、≤130 万像素）；保存时完整分辨率最高按上游规则 16,777,216 像素或可用内存 30% 自适应限制。
- 图片切割合并两方向同时反选等组合结果按上游交叉重组，页面文案已注明；极端区间导致输出为空时回退为原图（不应触发，因滑块强制最小间距与方向语义）。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R71.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R70.md -->

## CHANGELOG_v2.6_R70

# 清风工具箱 v2.6（R70 持续增强）更新公告记录

> 记录时间：2026-12-22（UTC+8）  
> 版本基线：**versionName 2.6 / versionCode 26（保持 2.6 不变）**  
> 主题：继续按用户要求直接移植上游源码——CryptX 文件签名与 ImageToolbox 图片切分

## 一、文件签名（直接移植 CryptX）

- 上游：`PersonX-46/CryptX`（MIT，Copyright (c) 2024 PersonX）。
- 原样复制三个文件到 `app/src/main/java/com/example/cryptography/signature/`，与上游逐字节一致、未改算法：
  - `KeyLoader.kt`：RSA-4096 密钥对生成（`generateKeyPair()`）、PKCS#8 私钥 PEM 与 X.509 公钥 PEM 编码/加载。
  - `Signer.kt`：`SHA256withRSA` 流式签名（8192 字节缓冲）。
  - `Verifier.kt`：`SHA256withRSA` 流式验签。
- 新增 `security/FileSignatureScreen.kt`，三页签：
  1. **生成密钥**：后台线程生成 RSA-4096，对私钥/公钥 PEM 做截断预览，可分别保存 `.pem` 或复制全文；离开页面后内存密钥清除。
  2. **签名文件**：选择任意文件与私钥 PEM（可复用本次生成的私钥），流式签名后展示签名长度与签名 SHA-256，可保存 `.sig` 原始二进制或复制 Base64。
  3. **验证签名**：选择原始文件、公钥 PEM 与 `.sig`，给出明确的「签名有效 / 签名无效」结论与原因提示。
- 本页只补 SAF 选文件与 `cacheDir` 临时 File 中转（上游 API 需要 `File`），操作后立即删除；单文件上限 512MB，PEM/签名文本上限 64KB，避免占满缓存。
- 路由 `QfRoutes.TOOL_SIGNATURE = "tool_signature"`；工具中心「安全」分类新增「文件签名」。
- 许可证沿用 R69 的 `licenses/CryptX-MIT.txt` 与 `app/src/main/assets/licenses/CRYPTX_MIT.txt`。

## 二、图片切分（直接移植 ImageToolbox）

- 上游：`T8RIN/ImageToolbox`（Apache-2.0，Copyright (c) 2026 T8RIN (Malik Mukhametzyanov)），`feature/image-splitting` 模块。
- 移植两个文件到 `app/src/main/java/com/t8rin/imagetoolbox/image_splitting/`：
  - `domain/SplitParams.kt`：保留 `withAspectRatio()` 按目标宽高比推算行列的算法与上游数据字段；`ImageFormat/Quality` 枚举替换为无依赖的本地 `SplitFormat`（PNG/JPEG）与 `quality: Int`。
  - `data/AndroidImageSplitter.kt`：保留切格双层循环与 `calculatePartSizes()` 逐格尺寸/百分比归一化算法；去掉上游 `ImageGetter`/`ShareProvider` 缓存和分享依赖，`split()` 直接返回 `List<Bitmap>`。
- 新增 `media/ImageSplitScreen.kt`：
  - 1–10 行 × 1–10 列（最多 100 张），预设 2×2 四宫格、3×3 九宫格、1×3、3×1。
  - 自定义各行/各列占比（正数、个数校验，按上游总和归一化，余数归最后一格）。
  - 「按宽高比推算」：支持 `1`、`16:9` 或小数，调用上游 `withAspectRatio()` 更新行列。
  - 预览用 `Canvas` 画出原图与按真实切分尺寸计算的网格分线；可切换 PNG 无损或 JPEG（质量 60–100）。
  - 保存通过 `OpenDocumentTree` 选择文件夹，在其中的 `qingfeng-split-yyyyMMdd-HHmmss` 子目录逐张写入 `tile-rXX-cXX.png/.jpg`，不覆盖原图。
  - 选图复用 `ImageStegoEngine.loadBitmap`（ImageDecoder，最多 800 万像素、软件位图）。
- 路由 `QfRoutes.TOOL_IMAGE_SPLIT = "tool_image_split"`；工具中心「设计」分类新增「图片切分」。
- 许可证沿用 R69 的 `licenses/ImageToolbox-Apache-2.0.txt` 与 `app/src/main/assets/licenses/IMAGETOOLBOX_APACHE-2.0.txt`。

## 三、公告与文档

- `core/AppVersion.kt` 新增置顶公告 `v2_6_upstream_port_signature_image_split_2026_12_22`。
- `README.md` 更新为 R70；`THIRD_PARTY_NOTICES.md` 新增第三十一节，记录上游文件、许可证与适配说明。
- 新增本文件与 `reports/ROUND299_R70_UPSTREAM_PORT_20261222.md`。
- 版本号保持 2.6 / versionCode 26 未变；未新增 Gradle 依赖。

## 四、验证与边界

- Release 编译、三 ABI 打包、签名与 DEX 校验见 ROUND299 报告。
- 无真机/模拟器：RSA-4096 密钥生成耗时、PEM 导入导出、签名/验签与相册切图保存尚未真机实测；本轮未执行 JVM 单测（4GB 构建机限制）。
- 验签页只接受本页/CryptX 生成的原始二进制 `.sig`（RSA-4096 为 512 字节），不自动解析 Base64 签名文本。
- 图片切分对超大图仍以 800 万像素为上限；10×10 会同时保留原图与中间格位图，极低内存设备可能较慢。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R70.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R69.md -->

## CHANGELOG_v2.6_R69

# 清风工具箱 v2.6（R69 持续增强）更新公告记录

> 记录时间：2026-12-22（UTC+8）  
> 版本基线：**versionName 2.6 / versionCode 26（保持 2.6 不变）**  
> 主题：按用户要求直接移植上游源码——ImageToolbox ASCII 字符画与 CryptX 文件隐写

## 一、ASCII 字符画（直接移植 ImageToolbox）

- 上游：`T8RIN/ImageToolbox`（Apache-2.0），文件 `lib/ascii/src/main/java/com/t8rin/ascii/ASCIIConverter.kt`。
- 直接复制到工程 `app/src/main/java/com/t8rin/ascii/ASCIIConverter.kt`，保留原包名 `com.t8rin.ascii`、原版权/许可头与全部转换实现（`convertToAscii`、`convertToAsciiBitmap`、`AsciiMapper`、`Gradient` 8 套字符梯度），不改写算法。
- 新增 `media/AsciiArtScreen.kt`：图片选择（复用 `ImageStegoEngine.loadBitmap` 800 万像素上限）、字号 8–36px、8 套梯度、反相亮度、字符文本 / 字符图像两种输出、复制字符画、保存 TXT、保存 PNG（等宽字体、黑色背景）。生成时按宽度 ≤1200px 采样，避免超大字符矩阵造成卡顿。
- 路由 `QfRoutes.TOOL_ASCII = "tool_ascii"`；工具中心「设计」分类新增「ASCII 字符画」。
- 许可证：`licenses/ImageToolbox-Apache-2.0.txt`、`app/src/main/assets/licenses/IMAGETOOLBOX_APACHE-2.0.txt`；未引入上游其他模块、Gradle 插件或资源。

## 二、文件隐写（直接移植 CryptX）

- 上游：`PersonX-46/CryptX`（MIT），文件 `cryptography/src/main/java/com/example/cryptography/utils/SteganographyUtils.kt`。
- 直接复制到工程 `app/src/main/java/com/example/cryptography/utils/SteganographyUtils.kt`，保留原包名、上游蓝通道 LSB 写入格式（`fileSize` + `fileNameSize` 两个大端 int + UTF-8 文件名 + 文件字节，每像素蓝色通道 1 bit）。
- 标注三处必要安全修复（`QF-PORT-FIX`，写入格式不变）：
  1. `canEmbed` 去掉上游把字节容量再次除以 8 的问题；
  2. 提取前校验文件名长度 ≤512 字节与总长度不超过图片容量，普通图片返回 null 而不是触发负数数组/OOM；
  3. 提取时按位直读像素，不再把整张图所有位装箱进 `List<Int>`；嵌入也改为从字节数组按位读取。
- 新增 `security/FileStegoScreen.kt`：任意文件选择（单文件上限约 976 KB，与 800 万像素封面容量匹配）、文件名显示、容量与所需字节实时校验、封面选图、生成并保存 PNG、从无损 PNG 提取文件名与内容、保存提取文件。文件读取限制在容量范围内，避免一次性读入超大文件。
- 路由 `QfRoutes.FILE_STEGO = "file_stego"`；工具中心「安全」分类新增「文件隐写」。
- 许可证：`licenses/CryptX-MIT.txt`、`app/src/main/assets/licenses/CRYPTX_MIT.txt`。

## 三、公告与文档

- `core/AppVersion.kt` 新增置顶公告 `v2_6_upstream_port_ascii_file_stego_2026_12_22`。
- `README.md` 更新为 R69；`THIRD_PARTY_NOTICES.md` 新增第三十节并记录上游文件、许可证与三处修改。
- 新增本文件与 `reports/ROUND298_R69_UPSTREAM_PORT_20261222.md`。
- 版本号保持 2.6 / versionCode 26 未变；未新增 Gradle 依赖。

## 四、验证与边界

- Release 编译、三 ABI 打包、签名与 DEX 校验见 ROUND298 报告。
- 无真机/模拟器：ASCII 文本朝向/字符密度/导出编码、文件隐写选文件与保存提取结果尚未真机实测；本轮未执行 JVM 单测（4GB 构建机限制）。
- 文件隐写页面只读取 CryptX 格式，与 R67 图片隐写页的文字格式互不通用；LSB 不提供加密，敏感文件需先 AES-256-GCM 加密。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R69.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R68.md -->

## CHANGELOG_v2.6_R68

# 清风工具箱 v2.6（R68 持续增强）更新公告记录

> 记录时间：2026-12-22（UTC+8）  
> 版本基线：**versionName 2.6 / versionCode 26（保持 2.6 不变）**  
> 主题：视频处理新增文字水印、图片水印与背景音乐

## 一、视频处理新增三项叠加能力

依据 `ROUND281_GITHUB_OPEN_SOURCE_PORT_20261213.md` 中 EpMedia / RxFFmpeg 的「LOGO、字幕、BGM」视频配方缺口；clean-room 自研，复用现有 `ffmpeg-kit-full`，无新增依赖。

- `media/videotools/VideoToolkitEngine.kt`：
  - `Operation` 新增 `TEXT`（文字水印）、`LOGO`（图片水印）、`BGM`（背景音乐）。
  - 新增 `OverlayPosition`（6 位置）、`TextSize`（3 档）、`TextColor`（白/黄/黑）、`LogoScale`（3 档）。
  - `Request` 新增 `text / textPosition / textSize / textColor / textBackground / logoFile / logoPosition / logoScale / logoOpacity / bgmFile / bgmVolume / bgmKeepOriginal`；输出名后缀 `text_overlay` / `logo_overlay` / `bgm`。
  - 新增 `prepareLogo`（复制到私有缓存 + 30 MB 上限 + `BitmapFactory` 边界校验）与 `prepareBgm`（复制 + 100 MB 上限 + `MediaMetadataRetriever` 时长校验），以及 `deleteAsset`。
  - 文字：按视频显示宽度（旋转 90/270 时交换宽高）计算字号，Canvas 绘制最多 3 行（按宽度逐字换行）、半透明圆角黑底、阴影，输出透明 PNG；FFmpeg `overlay` 叠加。
  - 图片水印：按显示宽度 × 比例算出目标宽度，`scale=<w>:-2,format=rgba,colorchannelmixer=aa=<opacity>` 后 `overlay`。
  - 背景音乐：`-stream_loop -1 -i` 循环；保留原声且视频有音轨时 `[1:a]volume,aresample[bgm];[0:a][bgm]amix=inputs=2:duration=first:dropout_transition=2[aout]`；否则只映射背景音乐；`-map 0:v:0 -c:v copy -c:a aac -b:a 128k -shortest`。
  - `buildOverlayCommand` 与 `overlayPosition` 暴露为 internal 便于单测；`processLegacy` 在合成后清理文字图层临时 PNG。
- `media/videotools/VideoToolkitScreen.kt`：
  - 新增文字水印面板（文本输入 120 字上限、位置/字号/颜色 chips、黑底开关）、图片水印面板（选图/更换/移除、位置/大小 chips、不透明度滑块）、背景音乐面板（选音乐/更换/移除、音量滑块、保留原声开关，无音轨时自动说明）。
  - logo 与 bgm 私有缓存文件在替换/移除/页面销毁时删除；开始按钮在未输入文字/未选图片/未选音乐时禁用。
  - `iconFor` 新增 TextFields / BrandingWatermark / MusicNote 图标。
- 工具中心 `视频处理` 条目说明与标签补「水印」「背景音乐」。
- 新增 `VideoOverlayTest`（6 项：文字命令、空文字校验、图片缩放/透明度/位置、旋转宽度、混音、无音轨/替换原声）。

## 二、公告与文档

- `core/AppVersion.kt` 新增置顶公告 `v2_6_enhance_video_overlay_bgm_2026_12_22`。
- `README.md` 更新为 R68；`THIRD_PARTY_NOTICES.md` 新增第二十九节。
- 新增本文件、`reports/ROUND297_R68_VIDEO_OVERLAY_20261222.md`。
- 版本号保持 2.6 / versionCode 26 未变。

## 三、验证与边界

- 编译、打包、三包校验见 ROUND297 报告。
- 无真机/模拟器：文字中文渲染、图片水印位置、背景音乐混音与循环截断均未真机实测；本轮未执行 JVM 单测（4GB 构建机限制）。
- 文字水印/图片水印会重编码视频（mpeg4 q4），背景音乐不重编码画面；未提供多图层同时叠加（每次选择一种操作）。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R68.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R67.md -->

## CHANGELOG_v2.6_R67

# 清风工具箱 v2.6（R67 持续增强）更新公告记录

> 记录时间：2026-12-22（UTC+8）  
> 版本基线：**versionName 2.6 / versionCode 26（保持 2.6 不变）**  
> 主题：新增「图片隐写」工具，音频工具箱补倒放 / 淡入淡出 / 混音

## 一、新增工具：图片隐写

- 依据 `ROUND281_GITHUB_OPEN_SOURCE_PORT_20261213.md` 中 CryptX（MIT）的「JPG/PNG 文件隐写」缺口；clean-room 自研，无上游源码/资源复制、无新增依赖。
- `security/ImageStegoEngine.kt`：
  - 数据格式：10 字节头（`QFLSB1` 魔数 + 4 字节大端 UTF-8 字节数）+ 文字负载，顺序写入像素 R/G/B 最低位，Alpha 不变。
  - 容量：`pixelCount * 3 / 8 - 10` 字节；单图限制 800 万像素；文字为空、容量不足、尺寸过小、魔数不符、长度异常均给出中文错误。
  - 纯像素函数 `embedPixels` / `extractPixels` 可 JVM 单测；Android 侧用 `ImageDecoder` 解码（软件位图），输出 PNG 通过 `ContentResolver` 写入。
- `security/ImageStegoScreen.kt`：
  - 页签「隐藏文字 / 提取文字」；相册选图（image/*）预览与容量提示、文字输入与字节数提示、写入并保存 PNG、提取结果可复制、状态/错误提示。
  - 明确提示：LSB 仅轻度隐藏不等同加密，重要内容先 AES-256-GCM；输出须为无损 PNG，JPEG/压缩/二次编辑会破坏数据。
- 入口：`QfRoutes.IMAGE_STEGO`（`image_stego`），`MainScreen` 注册；工具中心「安全」分类新增「图片隐写」（新，离线，显示在网格）。

## 二、音频工具箱增强

- `media/audio/AudioToolkitEngine.kt`：
  - 新增 `Operation.REVERSE`（`areverse` 倒放）、`Operation.FADE`（`afade` 入/出，时长 1/2/3/5 秒，超过总时长一半时自动缩短）、`Operation.MIX`（先统一 44.1kHz 立体声 FLTP，再 `amix=inputs=N:duration=longest:dropout_transition=2` 多轨叠加）。
  - `Operation` 增加 `multiInput` 标记（MERGE/MIX）；`Request` 增加 `fadeMs`、`totalDurationMs`；`expectedDurationMs` 对 MIX 取最长输入。
- `media/audio/AudioToolkitScreen.kt`：
  - 操作 chips 自动列出 8 种操作；合并/混音可多选（最多 12）、编号、移除、追加；其余操作只保留第 1 个文件并提示。
  - 淡入淡出卡片提供 1/2/3/5 秒档位与短音频自动缩短说明；开始按钮对 MERGE/MIX 要求至少 2 个文件。
- `AudioToolkitEngineTest` 新增倒放、淡入淡出（含短音频钳制）、混音（含多输入校验）参数测试。

## 三、公告与文档

- `core/AppVersion.kt` 新增置顶公告 `v2_6_enhance_image_stego_audio_more_2026_12_22`。
- `README.md` 更新为 R67；`THIRD_PARTY_NOTICES.md` 新增第二十八节。
- 新增本文件、`reports/ROUND296_R67_STEGO_AUDIO_20261222.md` 与 `ImageStegoEngineTest`（5 项像素/容量/损坏校验断言）。
- 版本号保持 2.6 / versionCode 26 未变。

## 四、验证与边界

- 编译、打包、三包校验见 ROUND296 报告。
- 无真机/模拟器：图片选图解码/保存 PNG/真实相册图片隐写提取、音频倒放/淡入淡出/混音尚未实测；本轮未执行 JVM 单测（4GB 构建机限制）。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R67.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R66.md -->

## CHANGELOG_v2.6_R66

# 清风工具箱 v2.6（R66 持续增强）更新公告记录

> 记录时间：2026-12-22（UTC+8）  
> 版本基线：**versionName 2.6 / versionCode 26（保持 2.6 不变）**  
> 主题：按 GitHub 开源补缺清单新增「音频工具箱」与「WebDAV 云备份」两项工具

## 一、新增工具：音频工具箱

- 依据 `ROUND281_GITHUB_OPEN_SOURCE_PORT_20261213.md`（EpMedia MIT 配方、RxFFmpeg 功能清单）；不引入第二个 FFmpeg，不复制上游代码，无新增依赖。
- `media/audio/AudioToolkitEngine.kt`：
  - 操作：格式转换、压缩、裁剪、变速（0.5x–2.0x，atempo 不变调）、合并（concat 滤镜，统一 44.1kHz/立体声/FLTP）。
  - 输出格式：MP3 / M4A / AAC / FLAC / WAV / OGG；码率 64–320 kbps；采样率自动 / 22.05k / 44.1k / 48k；无损格式忽略码率。
  - 输入通过应用私有缓存副本读取，输出写缓存文件，由系统文档选择器保存，不覆盖原文件。
  - 取消调用 `FFmpegKit.cancel`，失败时删除半成品并返回 FFmpeg 最后一行错误。
- `media/audio/AudioToolkitScreen.kt`：选择/追加/移除多文件、处理方式与参数 chips、裁剪双滑块、进度条与取消、输出结果保存与大小对比。
- 路由：`QfRoutes.AUDIO_TOOLKIT`（`audio_toolkit`），`MainScreen` 注册；工具中心新增「音频工具箱」条目（媒体分类）。

## 二、新增工具：WebDAV 云备份

- 依据开源补缺清单 P0「版本化云备份」与 Sardine（Apache-2.0）WebDAV 能力方向；使用工程已有 OkHttp 自实现（PROPFIND / MKCOL / PUT / GET / DELETE），未新增依赖。
- `data/backup/BackupRestoreManager.kt`：新增 `exportBytes`、`restoreFromBytes`，导出/恢复核心逻辑复用为 `buildExportBytes`、`restoreFromRaw`，原本机导入导出行为不变。
- `data/backup/WebDavBackupManager.kt`：
  - 配置：服务器地址（http/https 校验）、账号、应用密码（`LocalSecretBox` Android Keystore 加密保存，留空沿用旧密码）、云端目录（默认 `qingfeng-toolbox-backup`，自动 MKCOL）。
  - 上传：`qingfeng-backup-yyyyMMdd-HHmmss.json`，上传成功后仅保留最近 3 个版本；列表 PROPFIND 解析 href / 大小 / 修改时间；支持下载恢复与删除。
  - 错误提示区分 401/403/404/409/507；备份大小上限沿用 20 MB。
- `ui/screens/WebDavBackupScreen.kt`：配置表单、保存、测试连接、上传进度阶段、云端版本列表、恢复/删除二次确认、「上次恢复结果」摘要与 http 明文提示。
- 路由：`QfRoutes.WEBDAV_BACKUP`（`webdav_backup`），`MainScreen` 注册；工具中心新增「WebDAV 云备份」条目（安全分类，联网）。

## 三、公告与文档

- `core/AppVersion.kt` 新增置顶公告 `v2_6_enhance_audio_toolkit_webdav_backup_2026_12_22`。
- `README.md` 更新为 R66 持续增强；`THIRD_PARTY_NOTICES.md` 新增第二十七节（EpMedia / RxFFmpeg / Sardine / Nextcloud 参考边界）。
- 新增本文件、`reports/ROUND295_R66_AUDIO_WEBDAV_20261222.md` 与单测 `AudioToolkitEngineTest`（7 项参数/校验断言）。
- 版本号保持 2.6 / versionCode 26 未变。

## 四、验证与边界

- 编译/打包与三包校验见 ROUND295 报告。
- 无真机/模拟器：音频裁剪进度、各编码输出、合并多文件与真实 WebDAV 服务器（坚果云/Nextcloud）上传恢复均未实测；HTTPS 证书、重定向与服务端 PROPFIND 命名空间差异可能需真机微调。
- 未运行 Debug 全量编译/全量单测/新截图渲染（4GB 构建机限制）。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R66.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R65.md -->

## CHANGELOG_v2.6_R65

# 清风工具箱 v2.6（R65 持续增强）更新公告记录

> 记录时间：2026-12-22（UTC+8）  
> 版本基线：**versionName 2.6 / versionCode 26（保持 2.6 不变）**  
> 主题：主题套装收藏 + 阅读最长连续天数/复制统计 + 最近播放次数与排序

## 一、主题工作室：套装收藏

- `ui/theme/ThemePacks.kt` 新增 `ThemePackFavorites`：SharedPreferences `theme_pack_favorites` 保存收藏的套装 id 集合，仅接受 `ThemePacks.all` 中存在的 id；不写入主题导出文件，不改变当前主题。
- `ui/screens/ThemeStudioScreen.kt`：
  - 套装卡片 `ThemePackCard` 新增可选参数 `favorite`、`onToggleFavorite`；卡片右上角显示星标按钮（收藏为金色实心星，未收藏为描边星），点击切换并弹出 Snackbar 提示。
  - 筛选栏新增「收藏」；筛选结果为空时显示空态说明与「查看全部套装」按钮；标题右侧显示「N / 12 套」。

## 二、阅读统计：最长连续天数与复制摘要

- `reader/ReaderReadingStatsStore.kt` 新增 `longestStreak(history)`：过滤非法日期与 0 秒记录，按自然日计算历史最长连续阅读天数。
- `reader/ReaderHubScreen.kt`：
  - 阅读中心统计卡右侧摘要改为「连续 X 天 · 最长 Y 天 · 累计 Z 分钟」。
  - 热力图弹窗标题副标题同步显示「连续 X 天 · 最长 Y 天」；底部指标扩为 4 列（区间累计 / 有记录日均 / 单日最高 / 最长连续）。
  - AlertDialog 新增 dismissButton「复制统计」，把今日、目标、区间统计与选中日期详情拼成纯文本摘要复制到剪贴板，并 Toast 提示「阅读统计摘要已复制」。

## 三、最近播放：播放次数、排序与汇总

- `media/PlayHistory.kt`：`HistoryItem` 新增 `playCount: Int = 1`；`record` 对同 uri 累加次数（旧记录缺省 1 次）；JSON 序列化/反序列化兼容旧数据。
- `media/MusicHistoryScreen.kt`：
  - 新增排序 chip：最近播放 / 最常播放 / 按歌名 / 按时长，可与关键词搜索、时间筛选叠加。
  - 顶部汇总改为「共 N 首 · 累计播放 M 次」并在可用时追加「总时长 X 分钟 · 最多保留 100 条」。
  - 单曲副标题在播放次数 > 1 时显示「播放 N 次」。

## 四、公告与文档

- `core/AppVersion.kt` 新增置顶公告 `v2_6_enhance_theme_fav_reading_summary_history_sort_2026_12_22`。
- `README.md` 更新为 R65 持续增强；新增本文件与 `reports/ROUND294_R65_THEME_FAV_READING_SUMMARY_HISTORY_SORT_20261222.md`。
- 版本号保持 2.6 / versionCode 26 未变。

## 五、验证与边界

- Release 增量编译、DEX 合并、打包与三包校验结果见 ROUND294 报告。
- 仍无真机/模拟器：星标点击与收藏筛选、复制统计剪贴板、排序切换与输入法交互未真机实测；未运行 Debug 编译/全量单测/截图。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R65.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.6_R64.md -->

## CHANGELOG_v2.6_R64

# 清风工具箱 v2.6（R64 持续增强）更新公告记录

> 记录时间：2026-12-21（UTC+8）  
> 版本基线：**versionName 2.6 / versionCode 26（保持 2.6 不变）**  
> 主题：主题套装筛选 + 阅读热力图 90 天/点选详情 + 最近播放搜索与时间筛选

## 更正

- 纠正 R60–R63 误升的版本号：`AppVersion.NAME/CODE` 恢复 `2.6 / 26`，`app/build.gradle.kts` 恢复 `versionCode 26 / versionName "2.6"`；`AppVersion.kt` 中历史公告里可见的 2.7 / 2.8 / 2.9 / 3.0 / 3.1 / 3.2 / 3.3 版本字样统一改为「版本号仍为 2.6 / versionCode 26」，公告标题统一为「2.6 增强：…」（内部公告 id 不改，避免旧记录失效）。

## 一、主题工作室：套装筛选

- `ThemeStudioScreen.kt`：新增 `packFilter` 状态与 8 个筛选 chip（全部 / 浅色 / 深色 / 液态玻璃 / 圆角 / 原生 / 暖纸 / 清朗）。
- 筛选逻辑：浅色=`mode == "off"`、深色=`mode == "on"`，其余按 `style` 匹配；标题右侧显示「N 套」或「筛选 N / 12 套」。
- 保留原横滑 `LazyRow` 与 `ThemePackCard` 点卡立即应用行为，未改 `ThemePacks` 数据。

## 二、阅读热力图：30 / 90 天与点选详情

- `ReaderReadingStatsStore.dailySeries` 上限由 90 天放宽至 `MAX_HISTORY_DAYS`（120 天），仍保持 1..120 夹取。
- `ReaderHubScreen.kt`：
  - 入口文案从「30 天热力图」改为「阅读热力图」；今日目标快捷档位扩为 15 → 30 → 45 → 60 → 90 → 15 循环。
  - `ReadingHeatmapDialog` 增加 `rangeDays`（30/90）与 `selectedDate` 状态；90 天网格放在 `heightIn(max = 224.dp)` 的 `verticalScroll` 内滚动；底部统计标签随范围显示「30 天累计 / 90 天累计」。
  - 新增选中日期详情卡：月日与星期、今天标记、当天阅读分钟/秒数、完成当日目标百分比、距目标还差多少分钟或已达成提示；无记录显示「当天没有阅读记录」。
  - 所有日期格（含无记录的非空日期）可点选；选中格用 tertiary 2dp 描边，今天用 primary 1.5dp 描边并标「今」；图例右侧显示「点色块查看当天」。

## 三、音乐最近播放：搜索与时间筛选

- `MusicHistoryScreen.kt`：
  - 顶部新增搜索框（歌曲、歌手、专辑，忽略大小写，最多 40 字）与清除按钮。
  - 新增时间筛选 chip：全部 / 今天 / 近 7 天 / 近 30 天；显示「筛选 M 条 / 共 N 条」或总条数说明。
  - 筛选无结果时展示空态说明与「重置筛选」按钮；播放与清空逻辑保持不变（仍保留最近 100 条、去重规则不变）。

## 四、公告与文档

- `AppVersion.kt` 新增置顶公告 `v2_6_enhance_theme_heatmap_history_2026_12_21`（「2.6 增强：主题套装筛选、阅读热力图 90 天与播放历史筛选」），保留全部历史公告。
- `README.md` 顶部与当前版本段改为 v2.6 / 26（R64 持续增强），历史增强顺延列出。
- 新增 `reports/ROUND293_R64_THEME_FILTER_HEATMAP_HISTORY_20261221.md` 与发布包 `清风工具箱-v2.6-R64-正式包/`。

## 五、验证与边界

- Release 增量编译、DEX 合并、打包与三包校验结果见 ROUND293 报告。
- 仍无真机/模拟器：筛选 chip 点击、90 天滚动、热力图点选手感与搜索输入法交互未真机实测；未运行 Debug 编译/单测/截图（4GB 机构建限制）。

<!-- CHANGELOG_END:CHANGELOG_v2.6_R64.md -->

