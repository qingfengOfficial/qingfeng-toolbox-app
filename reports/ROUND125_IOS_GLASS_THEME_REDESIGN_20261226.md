# R125 iOS 主题与液态玻璃主题按参考规范重做（2026-12-26）

## 一、范围与决策

- 用户要求：「查看 UI 设计参考文件，然后重新做 iOS 主题和液态玻璃主题」。经澄清确认：
  - 范围：**全局主题 + 音乐模块两套一起重做**（`ThemeStyle.IOS` 与 `ThemeStyle.GLASS` / 音乐 `ios` 与 `glass`）。
  - 交付：**只编译校验，不出 APK 包**（未运行 `assembleDebug` / `assembleRelease` / `lintVital`）。
- 约束：不新增 Gradle 依赖；`versionCode 26 / versionName 2.6` 不变；不动原生/清朗/暖纸三套主题视觉；文本不出现参考品牌名；参考文档只读不改。
- 参考依据：`/home/user/refs/UI设计前端设计参考索引.md` → `refs/mochi-compose/docs/zh_CN/guide/ios-theme.md`（iOS 26.5 语义色映射、玻璃三档、玻璃只给浮动层）、`design-principles.md`（G2 连续圆角 26/28/32、行高 52dp、选中块 secondaryContainer、正文卡无描边无阴影）、`theme.md`；色值仅参考 `IosColors.kt` 数值，未拷代码。

## 二、改动清单

### 1. 新建令牌层 `ui/theme/QfIos26.kt`

- `QfIosPalette` + `LocalQfIosPalette`：iOS 26 清/暗全套语义色（tint `#0088FF / #0091FF`、grouped `#F2F2F7 / #000000`、卡片 `#FFFFFF / #1C1C1E`、系统绿 `#34C759 / #30D158`、separator、标签色等）。
- `qfIosColorScheme(dark)`：iOS 角色映射（primary=tint；background=grouped；surface=分组卡白；primaryContainer/secondaryContainer=secondaryFill 中性灰；outline=opaqueSeparator；outlineVariant=separator；surfaceTint=Transparent）。
- `qfGlassColorScheme(seed, dark, amoled)`：中性画布/卡片，seed 只作 primary/Container 强调色。
- `QfContinuousShape(radius, topOnly, bottomOnly)`：G2 连续圆角 Shape（自写 Path+cubicTo 近似，起始过渡段 1.28r、控制柄 0.45k）。
- `QfShapes26`：`section 26dp`、`card 28dp`、`control 14dp`、`small 10dp`、`dialog 28dp`、`panelTop 32dp 顶角`、`capsule`。
- `QfIosListMetrics`；`QfGlassGrade{REGULAR,THICK,FROSTED}`、`QfGlassSpec`、`qfGlassSpec()`（模糊 8/16dp×strength，中性 alpha 0.62/0.84 与 0.58/0.80 等）、`qfGlassBaseColor`、`qfGlassHairlineColor`。

### 2. 全局主题层

| 文件 | 改动 |
|---|---|
| `ui/theme/Theme.kt` | iOS 用 `qfIosColorScheme`、GLASS 用 `qfGlassColorScheme`；shapeScale（8/12/16/20/28）；字重/字距（iOS 标题 Bold -0.4sp、GLASS Medium -0.1sp；正文 iOS -0.2sp）；注入 `LocalQfIosPalette`；iOS 无壁纸不再叠渐变；`LiquidGlassBackdrop` 重写为纯中性画布（删主色 RadialGradient 色斑与斜罩）；`LiquidGlassSurface` 改中性玻璃（顶部高光 + 白细描边 + 28dp 连续圆角） |
| `ui/theme/QfDesignSystem.kt` | `QfPopupDefaults` dialog→28dp、sheet→顶角 32dp；`QfShape.*` 在 iOS/GLASS 返回 `QfContinuousShape`；`QfCardDefaults`：iOS 26dp 分组卡 / GLASS 28dp 实色卡（alpha=1、border 透明、shadow 0、tintAlpha 0）；`qfStylePreview` 样片与标签（「分组卡片 · 26dp 连续圆角」「浮层玻璃 · 28dp 连续圆角」）；`QfSurface` sheen=0 |
| `ui/theme/LiquidGlassIntegration.kt` | 重写为中性玻璃：`LiquidGlassConfig`（blur 8×strength、alpha 0.58/0.62、highlight、border、shadow、corner 28）、`Container/Card/NavBar(顶两角 28)/BottomBar(胶囊)/DialogSurface(Thick)`；无品牌色光斑 |
| `ui/theme/QfHazeGlass.kt` | `QfHazeGlassSurface`（默认 28dp 连续圆角、中性底+顶部高光+0.75dp 白细描边+Haze 模糊，tintAlpha≥0.74 判 Thick）；`QfHazeGlassMiniBar` 26dp |
| `ui/theme/QfIosControls.kt` | 系统蓝 `#0088FF/#0091FF`、发丝线 `#1F3C3C43/#80545458`、日期卡去边、滚轮高亮改连续圆角 10dp |
| `ui/theme/FeatureUi.kt` | `QfTopAppBar`：GLASS 走 Haze 玻璃（Regular 0.66）；iOS 用实色 surface + `QfCardDefaults` 形状/边/阴影 |
| `ui/theme/QfButtons.kt` | iOS 按钮形状改 `QfShape.capsule` |
| `ui/theme/ThemeComponents.kt` | `GlassCard` 改实色分组卡（`QfCardDefaults.shape` + surface） |
| `ui/LiquidCapsuleNav.kt` | iOS 也走中性玻璃；`navSpec = qfGlassSpec(REGULAR)`；iOS 胶囊；阴影中性；删主色径向光斑；选中块 `secondaryContainer`；中性玻璃渐变 |
| `ui/MainScreen.kt` | 全局任务条：GLASS 用 `qfGlassSpec(REGULAR)` 表面/发丝线/阴影/28dp；iOS 26dp 连续圆角、无描边无阴影 |

### 3. 首页 `ui/HomeScreen.kt`

- `HomeThemeVisual` 的 4 个形状字段类型 `RoundedCornerShape` → `Shape`。
- `homeThemeVisual()`：GLASS→`QfShapes26.card` / 控件 14dp 连续 / 胶囊，surface 实色、border `null`；IOS→`QfShapes26.card`、`section`、控件 14dp 连续、胶囊，surface 实色、border `null`；另三套主题分支数值保持不变。
- `IosHomeOverview`：操作坞/统计卡去边；统计卡改 `QfShapes26.section`。
- 玻璃 Hero（非 iOS 提前返回）：表面改实色、删顶部白渐变与斜向棱镜高光、chip 底改 `secondaryContainer`、去边、dock 去边。
- `QualityToolCard`：GLASS/IOS 填充改实色、去边；图标座玻璃改 `accent(0.18f)` 无边。
- `QuickEntryCell`：GLASS/IOS 去白边。
- `CategoryChip`：GLASS 选中 `secondaryContainer`、未选 `surface`、边透明。
- iOS 分段轨道：`QfShapes26.control` + 实色 `surfaceVariant`，无边。
- `IosHomeSearchBar` 保持 `RoundedCornerShape(10.dp)` 不动（静态契约）。

### 4. 音乐模块（子代理 B 完成后主代理复核修正）

| 文件 | 改动 |
|---|---|
| `media/MusicGlass.kt` | `musicColorScheme` 增 `ios→qfIosColorScheme`、`glass→qfGlassColorScheme(seed,dark,false)`；`musicCardColor` ios/glass 实色白/`#1C1C1E`；`glassBrush`/`iosBrush` 全中性；`iosShape()=QfShapes26.section`、新增 `glassShape()=QfShapes26.card`；iOS 边白 0.14/0.50 |
| `media/MusicTopBar.kt`、`MusicStyledNavBar.kt`、`MediaMiniPlayer.kt` | glass 形状→`QfShapes26.card`；iOS 阴影用 `MobiGlass` 环境/投影 |
| `media/MusicDiscoverScreen.kt` | `TopListCard` 形状类型改 `Shape`（ios→section、glass→card）；ios/glass 改实色卡（背景用单色 `Brush.linearGradient`，修掉首轮编译 Brush/Color 混用错误） |
| `media/MusicVisuals.kt` | `MusicAmbientBackdrop` 删 iOS 光斑；iOS/glass 画布 `#000000 / #F2F2F7`（主代理修正 iOS 深色底原为 `#1C1C1E`） |
| `media/MusicThemeSheet.kt` | 说明文案：glass「浮层毛玻璃 · 实色分组卡 · 28dp 连续圆角」、ios「分组列表 · 系统色板 · 26dp 连续圆角」 |

### 5. 设置与主题工作室

- `ui/screens/SettingsScreen.kt`：所有「圆角卡片」→「iOS 风格」（主题值行、主题卡、预览），`ThemePreviewCard` 补 `ios` 标题与副标题，`glass` 副标题改「中性玻璃浮层 · 实色分组卡 · 28dp 连续圆角」。
- `ui/screens/ThemeStudioScreen.kt`：`StudioChoice` 与样片「圆角卡片」→「iOS 风格」（两处）。

### 6. 审计脚本维护

- `tools/audit_theme_language.py`：同步预览标签，新增 `QfIos26` 令牌存在性检查、`LiquidGlassBackdrop` 无 `RadialGradient` 检查，平衡检查列表加入新文件。
- `tools/audit_home_ios.py`：公告入口断言同步为 `Icons.Default.Campaign` + `label = "公告"` + `onAnnouncement = onAnnouncement`（公告按钮已并入 `HomeActionDock`，旧断言早已失效）。
- `tools/audit_ios_controls.py`：`RoundedCornerShape(14.dp)` 旧断言改为 `QfShapes26.dialog`。

## 三、验证

- 编译：`:app:compileDebugKotlin --offline --max-workers=1 --no-daemon --no-parallel`，**BUILD SUCCESSFUL in 4m 2s**（日志 `build_r125.log` / `.tasks/r125-ios-glass-theme/verify.log`）。
  - 首轮失败 2 类：`HomeScreen.kt` 缺 `QfShapes26/QfContinuousShape` import；`MusicDiscoverScreen.kt:1365` `.background(when{...})` 分支 Brush/Color 混用致类型退化 `Any`。修复后第二轮通过，只剩既有 deprecation 警告。
- 静态审计（本轮改完后复跑）：
  - `audit_theme_language.py`：通过。
  - `audit_home_ios.py`：53 项通过。
  - `audit_ios_controls.py`：通过。执行中发现的 5 个直连 Material3 控件文件（`life/DanmakuScreen.kt`、`media/MusicDailyScreen.kt`、`media/WatermarkStudioScreen.kt`、`network/HttpFileServerScreen.kt`、`ui/screens/WhiteNoiseScreen.kt`）已顺带把 `Slider/Switch` 导入切到同签名的 `QfSlider/QfSwitch` 别名，iOS 主题下这些控件也走定制外观。
  - `audit_component_theme.py`：全工程 Material3 组件直连历史基线检查，仍有 55 个历史文件未迁移，与本轮无关，不作为本轮验收项。
- 未做：未打包 APK（用户选择只编译校验）；无 ADB/模拟器，未做实机或截图渲染验证；未跑 `screenshotTest`；未新增 AppVersion 公告条目（版本号不变且本轮不出包）。

## 四、已知边界与风险

- 视觉结论来自「编译通过 + 规范对照 + 静态契约」，不是像素级实测；实际观感（连续圆角曲率、模糊强度、深色层次）需装包后在真机确认。
- 仍有约 55 个历史文件直接使用其它 Material3 组件（Button/Checkbox 等，见 `audit_component_theme.py`），iOS 主题下这些组件不走 `Qf*` 定制外观，属既有缺口，本轮未扩大范围处理。
- 本轮无新包可交付；如需 APK，需另跑 `:app:assembleRelease`（建议 `-x lintVitalRelease -x lintVitalAnalyzeRelease`，4GB 容器先腾内存）。


## 五、全部界面截图图册（补充，2026-12-26 晚）

- 诉求：用户要求「把全部界面截图给我看设计」。用 screenshotTest 重新离线渲染工程内全部 134 个 `@Preview`。
- 环境关键点：布局渲染（layoutlib）必须用 **JDK 21**（`/home/user/android-build/jdk21`）——`com.kyant.backdrop` 的 `LayerBackdrop` 是 class version 65，JDK 17 下所有含 `LiquidCapsuleNav` 的预览（iOS 与液态玻璃首页等）报 `UnsupportedClassVersionError`。用 JDK 21 编译截图测试（`:app:compileDebugScreenshotTestKotlin`，约 10 分钟）后，再以 `-Xmx1300m` 分批 `:app:updateDebugScreenshotTest --tests <Class>` 渲染（4GB 容器全量单次跑会在 ~100 张后 test worker OOM）。
- 结果：134 个预览中 123 张可看（117 本轮新渲染 + 5 本轮结果与旧参考逐字节一致 + 1 旧版参考「权限中心」）；11 个预览因 layoutlib 环境限制无法离线渲染（`文件浏览/垃圾清理/诊断` IPackageManager、`手电筒` camera 服务、`红外遥控` ApplicationContext 转换、`放大镜` 空列表测量、`音乐首页/音乐排行榜页/歌单推荐/视频中心/R64 最近播放筛选` ExoPlayer `music_cache` 目录冲突），不代表示应缺失。
- 图册产物：`界面设计图-v2.6-R125/`（`index.html` + `assets/*.webp` 123 张共 5.85MB + `索引.txt` + `生成图册.py`），线上图册 `https://4mmmn38ww2v2u.doubao.link/app/app_17mrgftm152`（仅创建者可见）。图册含搜索、8 个分类筛选与灯箱看完整长图。
- 说明：全部为 `@Preview` 离线渲染图，不是真机/模拟器截图；Haze 模糊、动画首帧等在 layoutlib 中与真机可能不同。经验沉淀 `experience/compose-screenshot-render-jdk21-batching.md`。
