# Round265 · Google / Material 3 第五套主题

日期：2026-12-13
范围：主题枚举、M3 色板、动态取色、形状阶、按钮/卡片材质、排版、背景、首页 Hero、导航栏、设置页与主题工作室
结论：**新增可选的 Google / Material 3 主题，不是把主色换成蓝色，而是同时替换色板、动态色、形状阶、组件轮廓、卡片材质、排版、背景和首页/导航的视觉角色。**
状态：静态审计通过；按用户要求未跑 Gradle 全量编译，未打包 APK，未做真机逐页截图。

## 1. 为什么不是“只换颜色”

Material 3 的识别度来自一整套 token，而不是单一 primary：

| 层 | Google 主题的做法 | 旧四套主题的差异点 |
|---|---|---|
| 色彩 | M3 基线紫 26 个 color roles，含 `primaryContainer`、`secondaryContainer`、`surfaceContainer*`、`outlineVariant` | 原生/玻璃/iOS/暖纸各自色板 |
| 动态色 | Android 12+ 且开启动态取色时优先 `dynamicLightColorScheme` / `dynamicDarkColorScheme` | 旧主题把动态色当 seed，再重建品牌色板 |
| 形状 | 4 / 8 / 12 / 16 / 28dp 标准 M3 形状阶 | 原生 8/12/16/20/28、玻璃 10/14/20/26/32、iOS 12/14/18/22/30、暖纸 6/10/14/18/24 |
| 按钮 | Button / OutlinedButton / FilledTonalButton / FilterChip 胶囊，TextButton 8dp | 原生 12dp、玻璃胶囊、iOS 22dp、暖纸 6dp |
| 卡片 | 实色 `surface`、`outlineVariant` 30% 细描边、0dp 阴影、去品牌渐变 | 玻璃半透明高光、iOS 分组实色、暖纸纸卡、原生 2dp 阴影 |
| 排版 | Android 默认 Sans/Roboto，标题 0 字距，保留 M3 字重 | 玻璃负字距、iOS 负字距、暖纸衬线 |
| 背景 | 扁平 `#FFFBFE / #1C1B1F`，无径向品牌光、无白/黑遮罩 | 原生品牌径向光、玻璃 haze、iOS 分组灰、暖纸米纸 |
| 首页 | Hero 用 `primaryContainer` 色调卡，28dp 圆角，2dp 阴影；工具卡/快捷入口/分类 chip 用 `surfaceContainerHigh` | 四套首页规范各自材质 |
| 导航 | 28dp `surfaceContainer` 胶囊条，`secondaryContainer` 选中指示器 | 玻璃高光、iOS 实色分组、暖纸纸卡 |

## 2. 源码改动

### 2.1 主题入口与色板

`ui/theme/Theme.kt`

- `ThemeStyle` 扩为 `NATIVE, GOOGLE, GLASS, IOS, VOYAGE`。
- 新增 `buildGoogleLightScheme()`：M3 基线紫，补齐 `primary/onPrimary/primaryContainer/onPrimaryContainer`、secondary、tertiary、surface container 五级、outline、error 等角色。
- 新增 `buildGoogleDarkScheme(amoled)`：M3 深色基线；AMOLED 只压暗 `background/surface/surfaceContainerLowest/Low`，保留 `surfaceContainer/High` 层级。
- 新增 `googleAmoled(scheme, amoled)`：动态色 + AMOLED 时只覆盖背景层。
- `theme_style` 解析新增 `"google" -> ThemeStyle.GOOGLE`。
- `colorScheme` 分支：Google 优先使用 `systemDynamicScheme`，否则回落到基线紫。
- 形状阶：`extraSmall=4, small=8, medium=12, large=16, extraLarge=28`。
- 排版：`headingTracking=0.sp`、`headingWeight=null`，保留 Android 默认 Sans/Roboto 字重。
- 背景：`ThemeStyle.GOOGLE -> WallpaperBackdrop`，`WallpaperBackdrop` 的 Google 分支使用 `MaterialTheme.colorScheme.background`，不叠加径向品牌光/白黑遮罩；有自定义壁纸时仍保留壁纸层。

### 2.2 卡片与按钮组件

`ui/theme/QfDesignSystem.kt`

- `QfCardDefaults` 新增 Google 分支：`surfaceAlpha=1f`、`border=outlineVariant 30%`、`shadow=0dp`、`tintAlpha=0f`。
- `qfStylePreview("google")`：浅色 `#F3EDF7/#FFFBFE/#CAC4D0/#6750A4`，深色 `#211F26/#1C1B1F/#49454F/#D0BCFF`，16dp 卡片、0dp 阴影，文案“色调表面 · 16dp 卡片”。

`ui/theme/QfButtons.kt`

- `QfButtonDefaults.shape` Google -> `QfShape.capsule`。
- `QfButtonDefaults.textShape` Google -> `QfShape.small`（8dp）。
- Button / OutlinedButton / FilledTonalButton / FilterChip 自动走胶囊；TextButton 保持小圆角。

### 2.3 首页与导航

`ui/HomeScreen.kt`

- `homeThemeVisual()` 新增 `google` 规范：大卡 20dp、卡片 16dp、控件 12dp、chip 胶囊；`surface` 实色、`outlineVariant 36%` 描边、1dp 阴影。
- 首页搜索框 Google 28dp。
- Hero：28dp 圆角、`primaryContainer` 纯色调背景、`onPrimaryContainer` 文字、primary 10% chip 背景、primary 12% 描边、2dp 阴影。
- `QualityToolCard`：`surfaceContainerHigh -> surface` 渐变、`outlineVariant 32%` 描边。
- `QuickEntryCell`：`surfaceContainerHigh` 背景、`outlineVariant 30%` 描边、0dp 阴影。
- `CategoryChip`：选中 primary/onPrimary，未选中 `surfaceContainerHigh/onSurfaceVariant`；选中 primary 边框，未选中 `outlineVariant 55%`。

`ui/LiquidCapsuleNav.kt`

- 导航条 28dp 圆角、3dp 阴影、`surfaceContainer` 背景、`outlineVariant 40%` 描边。
- 选中指示器 `secondaryContainer`、18dp 圆角；选中图标/文字 `onSecondaryContainer`，未选中 `onSurfaceVariant`。

`ui/MainScreen.kt`

- 底部悬浮任务条 Google：16dp 圆角、`surfaceContainer`、`outlineVariant 40%` 描边。

### 2.4 设置与主题工作室

`ui/screens/SettingsScreen.kt`

- 主题风格摘要新增 `"google" -> "Google 风格"`。
- 主题弹窗在原有 2×2 卡片后新增全宽 Google 卡片，切换后保存 `google`、刷新小组件并重建 Activity。
- 主题弹窗内容改为 `verticalScroll(rememberScrollState())`，避免新增第五张卡后小屏弹窗底部按钮被挤出。
- `ThemePreviewCard` 新增标题“Google Material 3”、副标题“动态取色 · 色调表面 · 胶囊按钮 · 16dp 卡片”。

`ui/screens/ThemeStudioScreen.kt`

- 新增全宽 `StudioChoice("Google 风格", "google", ...)`，图标 `Icons.Default.Palette`。
- 主题工作室仍通过 `qfStylePreview(id)` 显示目标风格的真实圆角/表面/描边/阴影/强调色。

### 2.5 动效与章节标题

`ui/theme/QfMotionLanguage.kt`

- Google 暂复用 `NativeMotion`（Material 标准动效），不新增 `QfMotionFlavor`，避免 ReaderHub/MainScreen 的 exhaustive when 连锁改动。

`ui/theme/FeatureUi.kt`

- Google 章节标题使用 `SemiBold`，与 M3 title 层级一致。

## 3. 静态验证

```bash
cd /home/user/Doubao/chats/38458298403296514/src
python3 tools/audit_google_theme.py
```

结果：退出码 0。

```text
Google 主题静态审计：通过
  ThemeStyle.GOOGLE 引用：31
  检查：枚举/动态色/基线色/形状阶/排版/卡片/按钮/首页/导航/设置/工作室/动效/穷举 when/括号
```

`audit_google_theme.py` 覆盖：

- `ThemeStyle.GOOGLE`、`theme_style=google` 解析；
- Google 明暗基线与动态色调用；
- 4/8/12/16/28dp 形状阶；
- Roboto/默认 Sans 字距与字重；
- `QfCardDefaults` 实色/零阴影/去渐变；
- 胶囊按钮与 8dp TextButton；
- 首页、导航、底部任务条、设置页、主题工作室、动效、章节标题接入；
- `Theme.kt` / `QfButtons.kt` / `QfDesignSystem.kt` 的 `when` 穷举分支；
- 10 个改动文件的括号平衡（忽略字符串与注释）。

```bash
python3 tools/audit_component_theme.py
python3 tools/audit_theme_language.py
python3 tools/audit_popup_shapes.py
```

结果：均退出码 0。

```text
通过：Qf 按钮/筛选片包装已定义，五套主题形状分支齐全（含 Google）。
通过：屏幕层不再直接导入 Material3 Button/OutlinedButton/TextButton/FilterChip/FilledTonalButton。
统计：Button 64/64，OutlinedButton 57/57，TextButton 76/76，FilterChip 49/49，FilledTonalButton 7/7
通过：主题形状、材质、排版、顶栏、章节标题与主题预览均已接入主题语言。
扫描：AlertDialog 102 个，ModalBottomSheet 18 个，DatePickerDialog 4 个，TimePickerDialog 1 个，Dialog 3 个
通过：弹窗外层圆角均符合 QfPopupDefaults 规范。
```

```bash
grep -rn "ThemeStyle.GOOGLE" app/src/main/java/com/toolbox/allinone --include=*.kt | wc -l
```

结果：`31`。

## 4. 设计依据

- M3 色彩系统与 26 个 color roles：https://m3.material.io/styles/color/system/how-the-system-works
- Color roles / surface container：https://m3.material.io/styles/color/roles
- M3 形状阶 4/8/12/16/28：https://m3.material.io/blog/android-stable-release-1-7-0/
- M3 Compose 主题与 Typography：https://m3.material.io/blog/material-3-compose-stable
- M3 Expressive 动效与形状：https://m3.material.io/blog/building-with-m3-expressive

## 5. 未做与风险

- **未跑 Gradle、未打包 APK、未真机截图**；本轮只做静态审计。最大风险仍是 Kotlin 类型解析或 Material3 版本差异导致的编译错误，静态脚本不能替代编译器。
- **动态色只在 Android 12+ 且 `dynamic_color=true` 时生效**；关闭动态色或低版本时回落到 M3 基线紫，此时自定义 accent / 预设色不会改写 Google 色板。这是有意的“基线可预测”取舍，但和旧四套主题“用户选色优先”的行为不同。
- **Google 主题暂未进入音乐模块的独立主题选择**。音乐模块仍有自己的 `MusicThemePrefs`（native/glass/ios/voyage），本轮没有把 `google` 加到音乐主题面板；主应用其他页面会跟随 `ThemeStyle.GOOGLE`。
- **未引入 Material 3 Expressive 依赖**。`ButtonGroup`、`SplitButton`、`LoadingIndicator`、spring motion 等 Expressive 组件没有加入，避免新依赖和本轮范围膨胀；Google 动效暂复用 `NativeMotion`。
- **未做输入框/原生 Card 的全量 Qf 包装**。`OutlinedTextField` 197 处、`Card` 70 处、`ElevatedCard` 43 处仍是 Material3 默认形状/材质，Round264 已记录；Google 主题目前通过 `MaterialTheme.shapes` 和局部卡片分支间接影响，不是全部重写。
- **主题弹窗新增滚动**，但未在真机验证小屏/大字体/横屏下的实际高度；需要在设备上确认滚动区域与底部“完成”按钮不冲突。
- 未改业务逻辑、路由、数据、播放器/阅读器/下载队列行为、第三方依赖、四套旧主题的视觉数值；版本仍为 `2.3 / versionCode 93`。
